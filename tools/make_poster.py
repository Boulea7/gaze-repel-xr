#!/usr/bin/env python3
"""Compatibility entry point for the Gaze Repel brand artwork pipeline.

The former ``make_poster.py`` was the vibelab-starter Hello Space placeholder
generator (hardcoded template copy and ``github.com/Boulea7/vibelab-starter``
footer). Finding #10 of the 22-item review required replacing every store
material with original Gaze Repel BlobArt branding, so the real pipeline now
lives in ``make_brand_art.py`` and produces:

  store/source/icon-source-1024.png   original OVERTIME blob transparent source
  store/poster-2560x1440.jpg          branded wide poster
  store/square-poster-1024.jpg       Space Program square poster
  store/detail-1.jpg                  branded settlement/achievement illustration

This shim keeps the historical command name referenced by
``tools/vibelab_check.py`` hints and older docs working::

    python3 tools/make_poster.py
    uv run --with pillow python tools/make_poster.py

Both are equivalent to running ``tools/make_brand_art.py``. Real PICO Space Pro
headset captures should still replace ``store/detail-1.jpg`` (and add
``detail-2.jpg`` …) before submission; see ``store/README.md``.
"""

from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from make_brand_art import main  # noqa: E402

if __name__ == "__main__":
    raise SystemExit(main())
