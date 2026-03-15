"""
Facebook profile validator.
Visits a poster's profile to check for scam indicators:
- Profile photo exists
- Account age (join year)
- Friends list visibility
Computes a trust score.
"""

from __future__ import annotations

import logging
from playwright.sync_api import Page

from utils import human_delay, extract_join_year

logger = logging.getLogger(__name__)

SELECTORS = {
    # Profile photo (the main avatar image)
    "profile_photo": 'image, svg image, a[href*="/photo"] img, g image',

    # "About" section or intro that may contain join date
    "about_section": '[data-pagelet="ProfileTilesFeed_0"]',

    # Join date text (usually in the Intro / About section)
    "join_text": 'span:has-text("Joined"), span:has-text("joined")',

    # Friends section/link
    "friends_link": 'a[href*="/friends"]',
    "friends_count_text": 'span:has-text("friends"), a:has-text("friends")',
}

# Default placeholder avatar patterns (Facebook's generic silhouette)
PLACEHOLDER_PATTERNS = [
    "static.xx.fbcdn.net",         # often used for default avatars
    "silhouette",
    "default_avatar",
    "rsrc.php",                     # Facebook static resources (sometimes default avatars)
]


def validate_profile(page: Page, profile_url: str, config: dict) -> dict:
    """
    Visit a Facebook profile and assess trustworthiness.

    Returns dict with:
        - has_photo: bool
        - join_year: int | None
        - friends_visible: bool
        - score: int (0-100)
    """
    validation = {
        "has_photo": False,
        "join_year": None,
        "friends_visible": False,
        "score": 0,
    }

    if not profile_url:
        return validation

    try:
        logger.debug(f"Validating profile: {profile_url}")

        # Navigate to the profile's About page for join date
        about_url = profile_url.rstrip("/") + "/about"
        page.goto(about_url, wait_until="domcontentloaded", timeout=15000)
        human_delay(minimum=2.0, maximum=4.0)

        # ── Check profile photo ──
        validation["has_photo"] = _check_profile_photo(page)

        # ── Check join date ──
        validation["join_year"] = _check_join_date(page)

        # ── Check friends visibility ──
        validation["friends_visible"] = _check_friends_visible(page)

        # ── Compute score ──
        validation["score"] = _compute_score(validation, config)

        logger.debug(
            f"  Profile validation: photo={validation['has_photo']}, "
            f"joined={validation['join_year']}, "
            f"friends={validation['friends_visible']}, "
            f"score={validation['score']}"
        )

    except Exception as e:
        logger.warning(f"Profile validation failed for {profile_url}: {e}")
        # Return partial results with low score
        validation["score"] = 10

    return validation


def _check_profile_photo(page: Page) -> bool:
    """Check if the profile has a real (non-default) photo."""

    # Look for profile photo elements
    photo_elements = page.query_selector_all("image, img")

    for el in photo_elements:
        src = el.get_attribute("href") or el.get_attribute("src") or ""

        # Skip tiny images (icons, emojis)
        width = el.get_attribute("width")
        height = el.get_attribute("height")
        if width and height:
            try:
                if int(width) < 80 or int(height) < 80:
                    continue
            except ValueError:
                pass

        # Check if it's a real photo (not a placeholder)
        if src and not any(pattern in src for pattern in PLACEHOLDER_PATTERNS):
            if "scontent" in src:  # user-uploaded photos use scontent CDN
                return True

    return False


def _check_join_date(page: Page) -> int | None:
    """Extract the Facebook join year from the About/Intro section."""

    # Look for "Joined" text anywhere on the about page
    try:
        join_elements = page.query_selector_all("span")
        for el in join_elements:
            text = el.inner_text()
            if "joined" in text.lower() or "member since" in text.lower():
                year = extract_join_year(text)
                if year:
                    return year
    except Exception:
        pass

    # Try the full page text as fallback
    try:
        page_text = page.inner_text("body")
        return extract_join_year(page_text)
    except Exception:
        return None


def _check_friends_visible(page: Page) -> bool:
    """Check if the profile has a visible friends section/count."""

    friends_el = page.query_selector(SELECTORS["friends_link"])
    if not friends_el:
        friends_el = page.query_selector(SELECTORS["friends_count_text"])

    if friends_el:
        text = friends_el.inner_text()
        # If we can see "X friends", the list is visible
        if "friend" in text.lower():
            return True

    return False


def _compute_score(validation: dict, config: dict) -> int:
    """
    Compute a trust score from 0-100 based on validation results.
    Uses weights from config.
    """
    weights = config.get("validation", {})
    score = 0

    # Profile photo
    if validation["has_photo"]:
        score += weights.get("has_profile_photo", 30)

    # Account age
    join_year = validation.get("join_year")
    if join_year:
        cutoff = 2022  # configurable: accounts before this year get full points
        if join_year <= cutoff:
            score += weights.get("account_before_2022", 30)
        elif join_year <= 2024:
            # Partial credit for somewhat older accounts
            score += weights.get("account_before_2022", 30) // 2

    # Friends visible
    if validation["friends_visible"]:
        score += weights.get("friends_visible", 15)

    return min(score, 100)


def validate_listings_batch(page: Page, listings: list[dict], config: dict) -> list[dict]:
    """
    Validate a batch of listings by visiting each poster's profile.

    Args:
        page: Playwright page
        listings: List of listing dicts with poster_profile_url
        config: Parsed config

    Returns:
        List of validation result dicts with listing_id
    """
    max_validations = config.get("scraping", {}).get("max_profile_validations_per_run", 20)
    results = []

    for i, listing in enumerate(listings[:max_validations]):
        profile_url = listing.get("poster_profile_url")
        if not profile_url:
            continue

        logger.info(f"Validating profile {i+1}/{min(len(listings), max_validations)}: {listing.get('poster_name', 'Unknown')}")

        validation = validate_profile(page, profile_url, config)
        validation["listing_id"] = listing["id"]
        results.append(validation)

        # Be extra cautious with delays when visiting profiles
        human_delay(mean=4.0, std=1.5, minimum=2.5, maximum=7.0)

    return results
