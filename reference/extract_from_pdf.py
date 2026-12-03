"""Extract the five NxD4S skin images and reference masks from the research paper PDF.

Fallback for when the team's original skin{k}.jpg / mask{k}.png files are not available.
The paper's Figure 3 (page 31) holds the five photos and Figure 4 (page 32) the five
masks, each panel about 225 px and JPEG-compressed, so weights trained on these are an
approximation of the paper's.

Usage: python extract_from_pdf.py <paper.pdf> <output-dir>
Writes skin1.png .. skin5.png and mask1.png .. mask5.png.
"""

import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image

PHOTO_PAGE = 31
MASK_PAGE = 32
PANEL_COUNT = 5


def extract_page_image(pdf: Path, page: int, workdir: Path) -> Image.Image:
    prefix = workdir / f"page{page}"
    subprocess.run(
        ["pdfimages", "-f", str(page), "-l", str(page), "-png", str(pdf), str(prefix)],
        check=True,
    )
    found = sorted(workdir.glob(f"page{page}-*.png"))
    if len(found) != 1:
        raise RuntimeError(f"Expected one image on page {page}, found {len(found)}")
    return Image.open(found[0]).convert("RGB")


def runs(flags: np.ndarray, min_length: int) -> list[tuple[int, int]]:
    """Return [start, end) index ranges where flags is True for at least min_length items."""
    result, start = [], None
    for i, flag in enumerate(list(flags) + [False]):
        if flag and start is None:
            start = i
        elif not flag and start is not None:
            if i - start >= min_length:
                result.append((start, i))
            start = None
    return result


def find_panels(content: np.ndarray, row_limit: int) -> list[tuple[int, int, int, int]]:
    """Locate PANEL_COUNT square panels in a boolean content map, above row_limit.

    Panels are the longest row band where content dominates; title text above them is
    short and is skipped by taking the longest band.
    """
    area = content[:row_limit]
    row_bands = runs(area.mean(axis=1) > 0.3, min_length=50)
    if not row_bands:
        raise RuntimeError("No panel rows found")
    top, bottom = max(row_bands, key=lambda band: band[1] - band[0])
    col_bands = runs(area[top:bottom].mean(axis=0) > 0.5, min_length=50)
    if len(col_bands) != PANEL_COUNT:
        raise RuntimeError(f"Expected {PANEL_COUNT} panels, found {len(col_bands)}")
    return [(left, top, right, bottom) for left, right in col_bands]


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    pdf, out_dir = Path(sys.argv[1]), Path(sys.argv[2])
    out_dir.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        photos = extract_page_image(pdf, PHOTO_PAGE, Path(tmp))
        masks = extract_page_image(pdf, MASK_PAGE, Path(tmp))

    photo_pixels = np.asarray(photos, dtype=np.int16)
    not_white = (photo_pixels < 235).any(axis=2)
    photo_panels = find_panels(not_white, row_limit=photo_pixels.shape[0])

    mask_pixels = np.asarray(masks.convert("L"), dtype=np.int16)
    dark = mask_pixels < 60
    mask_panels = find_panels(dark, row_limit=mask_pixels.shape[0] // 2)

    for k, (photo_box, mask_box) in enumerate(zip(photo_panels, mask_panels), start=1):
        photos.crop(photo_box).save(out_dir / f"skin{k}.png")
        mask = masks.convert("L").crop(mask_box)
        binary = (np.asarray(mask) >= 128).astype(np.uint8) * 255
        Image.fromarray(binary).save(out_dir / f"mask{k}.png")
        print(f"skin{k}: {photo_box}  mask{k}: {mask_box}")


if __name__ == "__main__":
    main()
