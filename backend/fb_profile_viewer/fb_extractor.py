"""
FacebookPublicExtractor — refactored public-only Facebook profile info extractor.

Important rules:
- Extracts ONLY publicly visible fields (or fields visible to an optional user-supplied
  session cookie). Never attempts to bypass privacy controls or access friends-only data.
- Enforces strict HTTPS + Facebook host allowlist + redirect IP validation so requests
  can never target internal/private network addresses.
- Strips tracking query parameters (rdid, share_url, mibextid, fbclid, etc.).
- Never logs cookies, tokens, or raw HTML payloads containing session data.
"""

from __future__ import annotations

import ipaddress
import json
import re
import socket
import time
from datetime import datetime, timezone
from typing import Any, Dict, List, Optional, Tuple
from urllib.parse import parse_qs, urlencode, urljoin, urlparse, urlunparse

import requests
from bs4 import BeautifulSoup

ALLOWED_FB_HOSTS = {
    "facebook.com",
    "www.facebook.com",
    "m.facebook.com",
    "mbasic.facebook.com",
    "web.facebook.com",
    "fb.com",
    "www.fb.com",
    "fb.me",
}

STRIP_QUERY_PARAMS = {
    "rdid",
    "share_url",
    "mibextid",
    "fbclid",
    "ref",
    "refid",
    "refsrc",
    "paipv",
    "eav",
    "__tn__",
    "__cft__",
    "_rdr",
}

# Canonical About fields checked when computing restricted_fields
CANONICAL_ABOUT_FIELDS = [
    "bio",
    "gender",
    "birthday",
    "religion",
    "political_views",
    "languages",
    "quotes",
    "other_names",
    "favorites",
    "work",
    "education",
    "current_city",
    "hometown",
    "address",
    "relationship_status",
    "website",
    "email",
    "phone",
]

DESKTOP_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9",
}

MOBILE_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/124.0.0.0 Mobile Safari/537.36"
    ),
    "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    "Accept-Language": "en-US,en;q=0.9",
}


class ExtractorError(Exception):
    """Structured error carrying a wire-safe reason code for the mobile client."""

    def __init__(self, reason: str, message: str, http_status: int = 502) -> None:
        super().__init__(message)
        self.reason = reason
        self.message = message
        self.http_status = http_status


def _iso_now() -> str:
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


def _assert_safe_public_fb_url(url: str) -> str:
    parsed = urlparse(url)
    if parsed.scheme != "https":
        raise ExtractorError("invalid_url", "Only HTTPS Facebook URLs are allowed.", 400)
    host = (parsed.hostname or "").lower().rstrip(".")
    if host not in ALLOWED_FB_HOSTS:
        raise ExtractorError("invalid_url", "URL must point to facebook.com.", 400)

    # Reject loopback, private, link-local, multicast, and reserved IPs.
    try:
        infos = socket.getaddrinfo(host, 443, type=socket.SOCK_STREAM)
    except socket.gaierror as exc:
        raise ExtractorError("network_error", "Could not resolve Facebook host.", 502) from exc

    for info in infos:
        ip_str = info[4][0]
        ip = ipaddress.ip_address(ip_str)
        if (
            ip.is_private
            or ip.is_loopback
            or ip.is_link_local
            or ip.is_multicast
            or ip.is_reserved
            or ip.is_unspecified
        ):
            raise ExtractorError("invalid_url", "Blocked disallowed target address.", 400)
    return url


def normalize_fb_url(raw_input: str) -> str:
    """
    Normalizes:
    - Numeric user IDs ("100001234567890") -> https://www.facebook.com/profile.php?id=...
    - /share/ links -> https://www.facebook.com/share/...
    - profile.php?id=... links (preserving only `id`)
    - Username links (stripping tracking query params)
    """
    raw = (raw_input or "").strip()
    if not raw:
        raise ExtractorError("invalid_url", "Please provide a Facebook profile URL or ID.", 400)

    if re.fullmatch(r"\d{5,22}", raw):
        return f"https://www.facebook.com/profile.php?id={raw}"

    if not raw.startswith(("http://", "https://")):
        raw = f"https://{raw}"

    parsed = urlparse(raw)
    host = (parsed.hostname or "").lower().rstrip(".")
    if host not in ALLOWED_FB_HOSTS:
        raise ExtractorError(
            "invalid_url",
            "Only facebook.com profile links (/share/, username, or profile.php?id=) are supported.",
            400,
        )

    # Upgrade to canonical HTTPS www.facebook.com while preserving path
    clean_host = "www.facebook.com"
    path = parsed.path or "/"
    qs = parse_qs(parsed.query, keep_blank_values=False)

    filtered_qs: Dict[str, List[str]] = {}
    for k, v in qs.items():
        lk = k.lower()
        if lk in STRIP_QUERY_PARAMS or lk.startswith("__cft__"):
            continue
        if path.rstrip("/").endswith("/profile.php"):
            if lk == "id":
                filtered_qs[k] = v
        else:
            filtered_qs[k] = v

    query_str = urlencode(filtered_qs, doseq=True)
    normalized = urlunparse(("https", clean_host, path, "", query_str, ""))
    return normalized


def _parse_cookie_header(raw_cookie: Optional[str]) -> Dict[str, str]:
    """Parses a Cookie header string into a dict without logging any values."""
    if not raw_cookie or not raw_cookie.strip():
        return {}
    jar: Dict[str, str] = {}
    for part in raw_cookie.split(";"):
        if "=" not in part:
            continue
        key, val = part.split("=", 1)
        k = key.strip()
        v = val.strip()
        if k and v and re.fullmatch(r"[A-Za-z0-9_.-]+", k):
            jar[k] = v
    return jar


def _clean_text(value: Optional[str]) -> Optional[str]:
    if not value:
        return None
    cleaned = re.sub(r"\s+", " ", value).strip()
    return cleaned or None


def _is_safe_image_url(url: Optional[str]) -> bool:
    if not url or not url.startswith("https://"):
        return False
    lower = url.lower()
    if any(bad in lower for bad in ("10790484_", "10354686_458448150919853_", "silhouette")):
        return False
    host = (urlparse(url).hostname or "").lower()
    return host.endswith(("fbcdn.net", "facebook.com", "fbsbx.com"))


def _is_noisy_context_text(text: str) -> bool:
    lower = text.lower().strip()
    if lower.startswith(("http://", "https://")):
        return True
    blocked = (
        "see all", "edit ", "add ", "manage ", "learn more", "privacy",
        "report ", "block ", "log in", "sign up", "create new account",
        "forgot password", "more options", "loading", "photos", "videos",
        "friends", "posts", "about", "reels", "mentions", "check-ins",
        "message", "follow", "unfollow", "like", "share", "comment",
        "profile locked", "locked his profile", "locked her profile",
        "locked their profile", "you can't see", "only his friends",
        "only her friends", "only their friends",
    )
    return any(lower == b.strip() or b in lower for b in blocked)


def _dedupe_preserve(items: List[str]) -> List[str]:
    seen = set()
    out: List[str] = []
    for item in items:
        if item and item not in seen:
            seen.add(item)
            out.append(item)
    return out


class FacebookPublicExtractor:
    """
    Fetches strictly publicly visible Facebook profile info and normalizes it into
    the schema consumed by the Unique DL Android client.
    """

    def __init__(self, timeout_sec: float = 15.0, max_retries: int = 2) -> None:
        self.timeout_sec = timeout_sec
        self.max_retries = max_retries

    def _safe_get(
        self,
        session: requests.Session,
        url: str,
        headers: Dict[str, str],
        max_redirects: int = 4,
    ) -> Tuple[int, str, str]:
        current = url
        for _ in range(max_redirects + 1):
            _assert_safe_public_fb_url(current)
            last_exc: Optional[Exception] = None
            resp: Optional[requests.Response] = None
            for attempt in range(self.max_retries + 1):
                try:
                    resp = session.get(
                        current,
                        headers=headers,
                        timeout=self.timeout_sec,
                        allow_redirects=False,
                    )
                    break
                except requests.Timeout as exc:
                    last_exc = exc
                    if attempt >= self.max_retries:
                        raise ExtractorError("timeout", "Request to Facebook timed out.", 504) from exc
                    time.sleep(0.5 * (attempt + 1))
                except requests.RequestException as exc:
                    last_exc = exc
                    if attempt >= self.max_retries:
                        raise ExtractorError("fetch_failed", "Could not reach Facebook.", 502) from exc
                    time.sleep(0.5 * (attempt + 1))

            if resp is None:
                raise ExtractorError("fetch_failed", str(last_exc or "Unknown network error"), 502)

            if resp.status_code in (301, 302, 303, 307, 308):
                loc = resp.headers.get("Location")
                if not loc:
                    return resp.status_code, current, ""
                next_url = urljoin(current, loc)
                # Stop at Facebook login redirects instead of chasing auth loops
                if "/login" in urlparse(next_url).path.lower() or "checkpoint" in next_url.lower():
                    return 401, next_url, ""
                current = next_url
                continue

            return resp.status_code, current, resp.text or ""

        raise ExtractorError("fetch_failed", "Too many redirects from Facebook.", 502)

    # ── Source: www (OpenGraph + embedded JSON) ────────────────────────────────
    def _extract_from_www_html(self, html: str, final_url: str) -> Dict[str, Any]:
        result: Dict[str, Any] = {
            "name": None,
            "username": None,
            "user_id": None,
            "profile_url": final_url,
            "bio": None,
            "category": None,
            "followers": None,
            "likes": None,
            "following": None,
            "talking_about": None,
            "joined_date": None,
            "verified": False,
            "extra_public_info": [],
            "current_city": None,
            "hometown": None,
            "relationship_status": None,
            "work": [],
            "education": [],
            "profile_pic": None,
            "cover_photo": None,
            "json_photos": [],
        }
        soup = BeautifulSoup(html, "html.parser")

        def meta_val(prop: str) -> Optional[str]:
            tag = soup.find("meta", attrs={"property": prop}) or soup.find("meta", attrs={"name": prop})
            if tag and tag.get("content"):
                return _clean_text(str(tag.get("content")))
            return None

        og_title = meta_val("og:title") or meta_val("twitter:title")
        if og_title:
            cleaned_title = re.sub(r"\s*\|\s*Facebook\s*$", "", og_title, flags=re.I).strip()
            if cleaned_title and cleaned_title.lower() not in {"facebook", "log in or sign up to view"}:
                result["name"] = cleaned_title

        og_desc = meta_val("og:description") or meta_val("twitter:description")
        if og_desc:
            m_likes = re.search(r"([0-9,.]+[KMBkmb]?)\s+likes", og_desc, flags=re.I)
            m_followers = re.search(r"([0-9,.]+[KMBkmb]?)\s+followers", og_desc, flags=re.I)
            m_following = re.search(r"([0-9,.]+[KMBkmb]?)\s+following", og_desc, flags=re.I)
            m_talking = re.search(r"([0-9,.]+[KMBkmb]?)\s+talking\s+about\s+this", og_desc, flags=re.I)
            if m_likes:
                result["likes"] = m_likes.group(1)
            if m_followers:
                result["followers"] = m_followers.group(1)
            if m_following:
                result["following"] = m_following.group(1)
            if m_talking:
                result["talking_about"] = m_talking.group(1)

            cleaned_bio = og_desc
            if result["name"] and cleaned_bio.lower().startswith(result["name"].lower()):
                cleaned_bio = cleaned_bio[len(result["name"]):].lstrip(". ·•-:")
            cleaned_bio = re.sub(
                r"^(?:[0-9,.]+[KMBkmb]?\s+(?:likes|followers|following|talking\s+about\s+this|were\s+here)\s*[·•.,|]?\s*)+",
                "",
                cleaned_bio,
                flags=re.I,
            ).strip(" .·•-:")
            if cleaned_bio and not cleaned_bio.lower().startswith(
                ("see posts, photos and more on facebook", "log into facebook", "join facebook to connect")
            ):
                result["bio"] = cleaned_bio

        og_image = meta_val("og:image") or meta_val("twitter:image")
        if og_image and _is_safe_image_url(og_image):
            result["profile_pic"] = og_image

        og_url = meta_val("og:url")
        if og_url and og_url.startswith("https://"):
            result["profile_url"] = og_url

        # ── Source: json (publicly embedded JSON-LD / script payload fields) ───
        for script in soup.find_all("script", attrs={"type": "application/ld+json"}):
            raw_json = script.string or ""
            try:
                payload = json.loads(raw_json)
            except ValueError:
                continue
            if isinstance(payload, dict):
                if not result["name"] and isinstance(payload.get("name"), str):
                    result["name"] = _clean_text(payload["name"])
                if not result["bio"] and isinstance(payload.get("description"), str):
                    result["bio"] = _clean_text(payload["description"])
                img = payload.get("image")
                if isinstance(img, str) and _is_safe_image_url(img):
                    result["profile_pic"] = result["profile_pic"] or img

        # Extract numeric ID / username strictly from public URL/markup
        id_match = (
            re.search(r"[?&]id=(\d{5,22})", result["profile_url"])
            or re.search(r'"userID"\s*:\s*"(\d{5,22})"', html)
            or re.search(r"fb://profile/(\d{5,22})", html)
        )
        if id_match:
            result["user_id"] = id_match.group(1)

        parsed = urlparse(result["profile_url"])
        seg = parsed.path.strip("/").split("/")[0] if parsed.path.strip("/") else ""
        if seg and seg.lower() not in {"profile.php", "people", "share", "pages", "login", "groups"}:
            if not re.fullmatch(r"\d+", seg):
                result["username"] = seg

        # Public cover photo URL hint in embedded Relay JSON (supports nested photo.image.uri)
        for anchor in re.finditer(r'"(?:cover_photo|focused_cover_photo|coverPhoto|profile_cover_photo)"\s*:\s*\{', html):
            window = html[anchor.end() : anchor.end() + 1400]
            for c_match in re.finditer(r'"(?:uri|url|source)"\s*:\s*"(https:(?:\\/|/)[^"]*scontent[^"]+)"', window):
                cover_url = c_match.group(1).replace("\\/", "/").replace("\\u0026", "&")
                if _is_safe_image_url(cover_url) and "t39.1997-6" not in cover_url:
                    result["cover_photo"] = cover_url
                    break
            if result["cover_photo"]:
                break

        # Public high-res image URIs exposed in timeline / photos markup (escaped or unescaped)
        raw_imgs = re.findall(r'"(?:uri|url|src|source)"\s*:\s*"(https:(?:\\/|/)scontent[^"]+)"', html)
        raw_imgs += re.findall(r'<img[^>]+src=["\'](https://scontent[^"\']+)["\']', html, flags=re.I)
        best_by_asset: Dict[str, Tuple[int, str]] = {}
        for u in raw_imgs:
            decoded = u.replace("\\/", "/").replace("\\u0026", "&")
            lower = decoded.lower()
            if not _is_safe_image_url(decoded):
                continue
            if any(bad in lower for bad in ("rsrc.php", "static.xx.fbcdn.net", "/emoji/", "t39.1997-6", "p50x50", "s50x50", "s100x100", "s130x130", "cp0_")):
                continue
            key_match = re.search(r"/(\d{5,}_\d{5,}_\d+[^/?&]*)", decoded)
            asset_key = key_match.group(1) if key_match else decoded.split("?", 1)[0]
            dim = re.search(r"[sp](\d{2,4})x(\d{2,4})", decoded)
            score = max(int(dim.group(1)), int(dim.group(2))) if dim else 1200
            prev = best_by_asset.get(asset_key)
            if prev is None or score > prev[0]:
                best_by_asset[asset_key] = (score, decoded)
        result["json_photos"] = [v[1] for v in best_by_asset.values()]

        # Verified badge, joined date & Relay intro/context items
        if re.search(r'"(?:is_verified|is_verified_badge_enabled|show_verified_badge)"\s*:\s*true', html):
            result["verified"] = True
        joined_m = re.search(r"\bJoined\s+([A-Z][a-z]+\s+\d{4})\b", html)
        if joined_m:
            result["joined_date"] = joined_m.group(1)

        extras: List[str] = []
        for anchor in re.finditer(r'"(?:timeline_context_items|profile_tile_items|intro_card_items)"\s*:\s*', html):
            window = html[anchor.end() : anchor.end() + 2500]
            for tm in re.finditer(r'"text"\s*:\s*\{\s*"text"\s*:\s*"([^"\\]{2,140}(?:\\.[^"\\]{0,60})*)"', window):
                try:
                    decoded = json.loads(f'"{tm.group(1)}"')
                except ValueError:
                    continue
                cleaned = _clean_text(decoded)
                if not cleaned or not (3 <= len(cleaned) <= 120):
                    continue
                lower = cleaned.lower()
                if lower.startswith("lives in ") and not result["current_city"]:
                    result["current_city"] = cleaned[9:].strip()
                elif lower.startswith("from ") and not result["hometown"]:
                    result["hometown"] = cleaned[5:].strip()
                elif lower.startswith("joined ") and not result["joined_date"]:
                    result["joined_date"] = cleaned[7:].strip()
                elif lower.startswith(("works at ", "worked at ")):
                    emp = cleaned.split(" at ", 1)[-1].strip()
                    if emp and not any(w.get("employer", "").lower() == emp.lower() for w in result["work"]):
                        result["work"].append({"employer": emp})
                elif lower.startswith(("studies at ", "went to ")):
                    school = re.sub(r"^(?:studies at|went to)\s+", "", cleaned, flags=re.I).strip()
                    if school and not any(e.get("school", "").lower() == school.lower() for e in result["education"]):
                        result["education"].append({"school": school})
                elif lower.startswith("studied ") and " at " in lower:
                    school = cleaned.split(" at ", 1)[-1].strip()
                    if school and not any(e.get("school", "").lower() == school.lower() for e in result["education"]):
                        result["education"].append({"school": school})
                elif lower in {
                    "single", "in a relationship", "engaged", "married",
                    "it's complicated", "in an open relationship", "widowed",
                    "separated", "divorced",
                } and not result["relationship_status"]:
                    result["relationship_status"] = cleaned
                elif not _is_noisy_context_text(cleaned):
                    extras.append(cleaned)
        result["extra_public_info"] = _dedupe_preserve(extras)[:12]

        return result

    # ── Source: mbasic / about (publicly visible About table text) ─────────────
    def _extract_about_from_mbasic(self, html: str) -> Dict[str, Any]:
        about: Dict[str, Any] = {
            "gender": None,
            "birthday": None,
            "religion": None,
            "political_views": None,
            "languages": [],
            "quotes": None,
            "other_names": [],
            "favorites": {
                "music": None,
                "movies": None,
                "tv_shows": None,
                "books": None,
                "sports": None,
                "games": None,
            },
            "work": [],
            "education": [],
            "current_city": None,
            "hometown": None,
            "address": None,
            "relationship_status": None,
            "website": None,
            "email": None,
            "phone": None,
        }
        soup = BeautifulSoup(html, "html.parser")
        rows = soup.find_all("tr")
        for row in rows:
            cells = row.find_all("td")
            if len(cells) < 2:
                continue
            label = (_clean_text(cells[0].get_text(" ", strip=True)) or "").lower()
            value = _clean_text(cells[1].get_text(" ", strip=True))
            if not value or value.lower() in {"none", "not specified"}:
                continue

            if label == "gender":
                about["gender"] = value
            elif label == "birthday":
                about["birthday"] = value
            elif label in {"religious views", "religion"}:
                about["religion"] = value
            elif label == "political views":
                about["political_views"] = value
            elif label == "languages":
                about["languages"] = _dedupe_preserve([x.strip() for x in value.split(",") if x.strip()])
            elif label == "relationship":
                about["relationship_status"] = value
            elif label == "current city":
                about["current_city"] = value
            elif label == "hometown":
                about["hometown"] = value
            elif label == "address":
                about["address"] = value
            elif label in {"websites", "website"}:
                about["website"] = value
            elif label == "email":
                about["email"] = value
            elif label in {"mobile", "phone", "phones"}:
                about["phone"] = value
            elif label == "music":
                about["favorites"]["music"] = value
            elif label == "movies":
                about["favorites"]["movies"] = value
            elif label in {"tv shows", "television"}:
                about["favorites"]["tv_shows"] = value
            elif label == "books":
                about["favorites"]["books"] = value
            elif label == "sports":
                about["favorites"]["sports"] = value
            elif label == "games":
                about["favorites"]["games"] = value

        # Public quotes & nicknames divs if present
        quote_block = soup.find(id="quote")
        if quote_block:
            txt = _clean_text(quote_block.get_text(" ", strip=True))
            if txt:
                about["quotes"] = re.sub(r"^Favorite quotes\s*", "", txt, flags=re.I).strip() or None

        nick_block = soup.find(id="nicknames")
        if nick_block:
            raw_nicks = [
                _clean_text(x.get_text(" ", strip=True))
                for x in nick_block.find_all("span")
            ]
            about["other_names"] = _dedupe_preserve([n for n in raw_nicks if n])

        return about

    def _build_photo_selection(self, all_photos: List[str]) -> Dict[str, Any]:
        """
        Matches the exact app photo grid rule:
        - If total > 10: latest_5_uploaded + first_5_uploaded
        - If total <= 10: selected_uploaded_photos = all unique photos
        """
        unique_photos = _dedupe_preserve([p for p in all_photos if _is_safe_image_url(p)])
        total = len(unique_photos)
        if total > 10:
            return {
                "total_uploaded_found": total,
                "latest_5_uploaded": unique_photos[:5],
                "first_5_uploaded": unique_photos[-5:],
                "selected_uploaded_photos": [],
            }
        return {
            "total_uploaded_found": total,
            "latest_5_uploaded": [],
            "first_5_uploaded": [],
            "selected_uploaded_photos": unique_photos,
        }

    def extract(self, raw_url: str, raw_cookie: Optional[str] = None) -> Dict[str, Any]:
        normalized_url = normalize_fb_url(raw_url)
        cookie_jar = _parse_cookie_header(raw_cookie)
        used_cookie = bool(cookie_jar)

        session = requests.Session()
        if cookie_jar:
            for k, v in cookie_jar.items():
                session.cookies.set(k, v, domain=".facebook.com")

        # 1) Fetch public desktop HTML (www + OpenGraph + json)
        status, final_url, html = self._safe_get(session, normalized_url, DESKTOP_HEADERS)
        if status == 404:
            raise ExtractorError("not_found", "Profile not found or deactivated.", 404)
        if status == 429:
            raise ExtractorError("rate_limited", "Facebook temporarily rate-limited requests.", 429)
        if status == 401 and used_cookie:
            raise ExtractorError("cookie_invalid", "Supplied cookie was rejected or expired.", 401)
        if status == 401 and not html:
            raise ExtractorError("login_required", "Facebook requires login to view this profile.", 403)

        lower_html = html.lower()
        if "login_form" in lower_html and "og:title" not in lower_html:
            if used_cookie:
                raise ExtractorError("cookie_invalid", "Supplied cookie appears expired or invalid.", 401)
            raise ExtractorError("login_required", "Facebook requires login to view this profile.", 403)

        www_data = self._extract_from_www_html(html, final_url)

        # 1b) Also inspect public /photos_by, /photos, /photos_all and /about tabs
        extra_tab_urls: List[str] = []
        if www_data.get("user_id"):
            uid = www_data["user_id"]
            extra_tab_urls = [
                f"https://www.facebook.com/profile.php?id={uid}&sk=photos_by",
                f"https://www.facebook.com/profile.php?id={uid}&sk=photos",
                f"https://www.facebook.com/profile.php?id={uid}&sk=photos_all",
                f"https://www.facebook.com/profile.php?id={uid}&sk=about",
            ]
        elif www_data.get("username"):
            uname = www_data["username"]
            extra_tab_urls = [
                f"https://www.facebook.com/{uname}/photos_by",
                f"https://www.facebook.com/{uname}/photos",
                f"https://www.facebook.com/{uname}/photos_all",
                f"https://www.facebook.com/{uname}/about",
            ]
        merged_photos = list(www_data.get("json_photos", []))
        merged_extras = list(www_data.get("extra_public_info", []))
        for tab_url in extra_tab_urls:
            try:
                t_status, t_final, t_html = self._safe_get(session, tab_url, DESKTOP_HEADERS)
                if t_status == 200 and t_html and "login_form" not in t_html.lower():
                    tab_parsed = self._extract_from_www_html(t_html, t_final)
                    if not www_data.get("cover_photo") and tab_parsed.get("cover_photo"):
                        www_data["cover_photo"] = tab_parsed["cover_photo"]
                    if not www_data.get("joined_date") and tab_parsed.get("joined_date"):
                        www_data["joined_date"] = tab_parsed["joined_date"]
                    if tab_parsed.get("verified"):
                        www_data["verified"] = True
                    if not www_data.get("current_city") and tab_parsed.get("current_city"):
                        www_data["current_city"] = tab_parsed["current_city"]
                    if not www_data.get("hometown") and tab_parsed.get("hometown"):
                        www_data["hometown"] = tab_parsed["hometown"]
                    if not www_data.get("relationship_status") and tab_parsed.get("relationship_status"):
                        www_data["relationship_status"] = tab_parsed["relationship_status"]
                    if not www_data.get("work") and tab_parsed.get("work"):
                        www_data["work"] = tab_parsed["work"]
                    if not www_data.get("education") and tab_parsed.get("education"):
                        www_data["education"] = tab_parsed["education"]
                    merged_extras.extend(tab_parsed.get("extra_public_info", []))
                    merged_photos.extend(tab_parsed.get("json_photos", []))
            except ExtractorError:
                pass
        www_data["json_photos"] = _dedupe_preserve(merged_photos)
        www_data["extra_public_info"] = _dedupe_preserve(merged_extras)[:12]

        # 1c) Best-effort Graph public HD profile picture check (respects silhouettes & privacy locks)
        if www_data.get("user_id") and re.fullmatch(r"\d{5,22}", str(www_data["user_id"])):
            try:
                g_resp = requests.get(
                    f"https://graph.facebook.com/{www_data['user_id']}/picture?width=2048&height=2048&redirect=false",
                    headers=DESKTOP_HEADERS,
                    timeout=8.0,
                )
                if g_resp.status_code == 200:
                    g_data = (g_resp.json() or {}).get("data") or {}
                    g_url = g_data.get("url")
                    if not g_data.get("is_silhouette") and isinstance(g_url, str) and _is_safe_image_url(g_url):
                        cur = www_data.get("profile_pic") or ""
                        if not cur or "lookaside.fbsbx.com" in cur or "fbcdn.net" not in cur:
                            www_data["profile_pic"] = g_url
            except (requests.RequestException, ValueError):
                pass

        # 2) Best-effort public mbasic About lookup (only visible to guest or supplied cookie)
        about_data: Dict[str, Any] = {
            "gender": None,
            "birthday": None,
            "religion": None,
            "political_views": None,
            "languages": [],
            "quotes": None,
            "other_names": [],
            "favorites": {
                "music": None,
                "movies": None,
                "tv_shows": None,
                "books": None,
                "sports": None,
                "games": None,
            },
            "work": [],
            "education": [],
            "current_city": None,
            "hometown": None,
            "address": None,
            "relationship_status": None,
            "website": None,
            "email": None,
            "phone": None,
        }

        mbasic_about_url = None
        if www_data.get("user_id"):
            mbasic_about_url = f"https://mbasic.facebook.com/profile.php?id={www_data['user_id']}&v=info"
        elif www_data.get("username"):
            mbasic_about_url = f"https://mbasic.facebook.com/{www_data['username']}/about"

        if mbasic_about_url:
            try:
                m_status, _, m_html = self._safe_get(session, mbasic_about_url, MOBILE_HEADERS)
                if m_status == 200 and m_html and "login_form" not in m_html.lower():
                    about_data = self._extract_about_from_mbasic(m_html)
            except ExtractorError:
                # Gracefully degrade to whatever public fields we already extracted
                pass

        photo_bundle = self._build_photo_selection(www_data.get("json_photos", []))

        data: Dict[str, Any] = {
            "name": www_data.get("name"),
            "username": www_data.get("username"),
            "user_id": www_data.get("user_id"),
            "profile_url": www_data.get("profile_url") or normalized_url,
            "bio": www_data.get("bio"),
            "category": www_data.get("category"),
            "gender": about_data["gender"],
            "followers": www_data.get("followers"),
            "likes": www_data.get("likes"),
            "following": www_data.get("following"),
            "talking_about": www_data.get("talking_about"),
            "birthday": about_data["birthday"],
            "religion": about_data["religion"],
            "political_views": about_data["political_views"],
            "languages": about_data["languages"],
            "quotes": about_data["quotes"],
            "other_names": about_data["other_names"],
            "favorites": about_data["favorites"],
            "work": about_data["work"] or www_data.get("work", []),
            "education": about_data["education"] or www_data.get("education", []),
            "current_city": about_data["current_city"] or www_data.get("current_city"),
            "hometown": about_data["hometown"] or www_data.get("hometown"),
            "address": about_data["address"],
            "relationship_status": about_data["relationship_status"] or www_data.get("relationship_status"),
            "website": about_data["website"],
            "email": about_data["email"],
            "phone": about_data["phone"],
            "joined_date": www_data.get("joined_date"),
            "verified": bool(www_data.get("verified")),
            "extra_public_info": www_data.get("extra_public_info", []),
            "profile_pic": www_data.get("profile_pic"),
            "cover_photo": www_data.get("cover_photo"),
            **photo_bundle,
        }

        if not data["name"] and not data["profile_pic"] and not data["user_id"]:
            raise ExtractorError("not_found", "No public profile data could be found.", 404)

        restricted_fields: List[str] = []
        for field in CANONICAL_ABOUT_FIELDS:
            val = data.get(field)
            if field == "favorites":
                has_fav = any(bool(v) for v in (val or {}).values())
                if not has_fav:
                    restricted_fields.append(field)
            elif not val:
                restricted_fields.append(field)

        if not data.get("cover_photo"):
            restricted_fields.append("cover_photo")
        if data.get("total_uploaded_found", 0) == 0:
            restricted_fields.append("uploaded_photos")

        about_null_ratio = sum(
            1 for f in CANONICAL_ABOUT_FIELDS if f in restricted_fields
        ) / float(len(CANONICAL_ABOUT_FIELDS))

        account_type = "restricted" if about_null_ratio > 0.65 else "public"

        return {
            "success": True,
            "account_type": account_type,
            "data": data,
            "restricted_fields": restricted_fields,
            "meta": {
                "fetched_at": _iso_now(),
                "used_cookie": used_cookie,
                "cached": False,
                "source": "backend_api",
            },
        }
