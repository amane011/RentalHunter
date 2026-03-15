"""
Database layer for Rental Hunter.
Handles SQLite schema creation and all CRUD operations.
"""

from __future__ import annotations

import sqlite3
import json
import os
from datetime import datetime
from contextlib import contextmanager
from typing import Optional


class Database:
    def __init__(self, db_path: str):
        self.db_path = os.path.abspath(db_path)
        os.makedirs(os.path.dirname(self.db_path), exist_ok=True)
        self._init_schema()

    @contextmanager
    def _connect(self):
        conn = sqlite3.connect(self.db_path)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA journal_mode=WAL")  # better concurrent read/write
        conn.execute("PRAGMA foreign_keys=ON")
        try:
            yield conn
            conn.commit()
        except Exception:
            conn.rollback()
            raise
        finally:
            conn.close()

    def _init_schema(self):
        with self._connect() as conn:
            conn.executescript("""
                CREATE TABLE IF NOT EXISTS listings (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    fb_listing_id TEXT UNIQUE,
                    title TEXT,
                    price INTEGER,
                    location TEXT,
                    description TEXT,
                    image_urls TEXT,
                    listing_url TEXT,
                    source_type TEXT,
                    source_name TEXT,
                    posted_at TIMESTAMP,
                    scraped_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

                    -- poster info
                    poster_name TEXT,
                    poster_profile_url TEXT,

                    -- validation fields
                    poster_has_photo BOOLEAN,
                    poster_join_year INTEGER,
                    poster_friends_visible BOOLEAN,
                    validation_score INTEGER,
                    is_validated BOOLEAN DEFAULT 0,

                    -- user interaction
                    is_favorite BOOLEAN DEFAULT 0,
                    is_dismissed BOOLEAN DEFAULT 0,
                    notes TEXT
                );

                CREATE TABLE IF NOT EXISTS groups (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT,
                    url TEXT UNIQUE,
                    is_active BOOLEAN DEFAULT 1,
                    last_scraped_at TIMESTAMP
                );

                CREATE TABLE IF NOT EXISTS scrape_runs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    started_at TIMESTAMP,
                    finished_at TIMESTAMP,
                    listings_found INTEGER DEFAULT 0,
                    new_listings INTEGER DEFAULT 0,
                    status TEXT
                );

                CREATE INDEX IF NOT EXISTS idx_listings_fb_id ON listings(fb_listing_id);
                CREATE INDEX IF NOT EXISTS idx_listings_price ON listings(price);
                CREATE INDEX IF NOT EXISTS idx_listings_scraped ON listings(scraped_at);
                CREATE INDEX IF NOT EXISTS idx_listings_validation ON listings(validation_score);
                CREATE INDEX IF NOT EXISTS idx_listings_source ON listings(source_type, source_name);
            """)

    # ── Listing CRUD ──────────────────────────────────────────

    def insert_listing(self, listing: dict) -> tuple[int | None, bool]:
        """
        Insert a listing. Returns (id, is_new).
        If the listing already exists (by fb_listing_id), returns (existing_id, False).
        """
        with self._connect() as conn:
            # Check for existing
            existing = conn.execute(
                "SELECT id FROM listings WHERE fb_listing_id = ?",
                (listing.get("fb_listing_id"),)
            ).fetchone()

            if existing:
                # Update last seen time, and image_urls if we now have them
                image_urls = listing.get("image_urls")
                if isinstance(image_urls, list):
                    image_urls = json.dumps(image_urls)
                conn.execute(
                    """UPDATE listings SET scraped_at = ?,
                        image_urls = CASE WHEN (image_urls IS NULL OR image_urls = '[]') AND ? != '[]'
                                         THEN ? ELSE image_urls END
                    WHERE id = ?""",
                    (datetime.now().isoformat(), image_urls or "[]", image_urls or "[]", existing["id"])
                )
                return existing["id"], False

            # Serialize image_urls list to JSON
            if isinstance(listing.get("image_urls"), list):
                listing["image_urls"] = json.dumps(listing["image_urls"])

            columns = [
                "fb_listing_id", "title", "price", "location", "description",
                "image_urls", "listing_url", "source_type", "source_name",
                "posted_at", "poster_name", "poster_profile_url"
            ]
            values = [listing.get(col) for col in columns]
            placeholders = ", ".join(["?"] * len(columns))
            col_names = ", ".join(columns)

            cursor = conn.execute(
                f"INSERT INTO listings ({col_names}) VALUES ({placeholders})",
                values
            )
            return cursor.lastrowid, True

    def update_validation(self, listing_id: int, validation: dict):
        """Update validation fields for a listing."""
        with self._connect() as conn:
            conn.execute(
                """UPDATE listings SET
                    poster_has_photo = ?,
                    poster_join_year = ?,
                    poster_friends_visible = ?,
                    validation_score = ?,
                    is_validated = 1
                WHERE id = ?""",
                (
                    validation.get("has_photo"),
                    validation.get("join_year"),
                    validation.get("friends_visible"),
                    validation.get("score"),
                    listing_id
                )
            )

    def get_unvalidated_listings(self, limit: int = 20) -> list[dict]:
        """Get listings that haven't been validated yet."""
        with self._connect() as conn:
            rows = conn.execute(
                """SELECT id, poster_profile_url, poster_name, price
                FROM listings
                WHERE is_validated = 0 AND poster_profile_url IS NOT NULL
                ORDER BY scraped_at DESC
                LIMIT ?""",
                (limit,)
            ).fetchall()
            return [dict(r) for r in rows]

    # ── Scrape Run Tracking ───────────────────────────────────

    def start_scrape_run(self) -> int:
        with self._connect() as conn:
            cursor = conn.execute(
                "INSERT INTO scrape_runs (started_at, status) VALUES (?, 'running')",
                (datetime.now().isoformat(),)
            )
            return cursor.lastrowid

    def finish_scrape_run(self, run_id: int, listings_found: int, new_listings: int, status: str = "success"):
        with self._connect() as conn:
            conn.execute(
                """UPDATE scrape_runs SET
                    finished_at = ?, listings_found = ?, new_listings = ?, status = ?
                WHERE id = ?""",
                (datetime.now().isoformat(), listings_found, new_listings, status, run_id)
            )

    # ── Group Management ──────────────────────────────────────

    def upsert_group(self, name: str, url: str):
        with self._connect() as conn:
            conn.execute(
                """INSERT INTO groups (name, url) VALUES (?, ?)
                ON CONFLICT(url) DO UPDATE SET name = excluded.name""",
                (name, url)
            )

    def update_group_scraped(self, url: str):
        with self._connect() as conn:
            conn.execute(
                "UPDATE groups SET last_scraped_at = ? WHERE url = ?",
                (datetime.now().isoformat(), url)
            )

    # ── Stats ─────────────────────────────────────────────────

    def get_stats(self) -> dict:
        with self._connect() as conn:
            total = conn.execute("SELECT COUNT(*) as c FROM listings").fetchone()["c"]
            new_today = conn.execute(
                "SELECT COUNT(*) as c FROM listings WHERE date(scraped_at) = date('now')"
            ).fetchone()["c"]
            last_run = conn.execute(
                "SELECT * FROM scrape_runs ORDER BY started_at DESC LIMIT 1"
            ).fetchone()

            return {
                "total_listings": total,
                "new_today": new_today,
                "last_run": dict(last_run) if last_run else None
            }
