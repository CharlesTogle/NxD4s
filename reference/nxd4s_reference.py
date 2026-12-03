"""Reference implementation of the NxD4S pipeline, used to check the app.

Follows the final pipeline in the paper's MATLAB code (Appendix B.12/B.13,
nxd4s_noise_comparison.m and nxd4s_segmentation_metrics.m), which produced the
published results.

1. Prints Dice per image against the reference masks (clean condition).
2. Writes a golden fixture (a synthetic 256x256 grayscale input plus the outputs computed
   here) to the app's test resources, so the Kotlin unit tests check that the app matches.
   The input is synthetic so no participant photo ends up in the repo.
3. Writes <data-dir>/gray/skin{k}.pgm and mask{k}.pgm, the dataset the Kotlin paper-findings
   tests read (PGM, because Android unit tests have no PNG/JPEG decoder).

Usage: python nxd4s_reference.py <data-dir> <app-module-dir>
<data-dir> holds skin1..5 (.jpg or .png) and mask1..5.png.
"""

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

IMAGE_SIZE = 256
SMOOTH_SIGMA = 1.2
BACKGROUND_SIGMA = 8.0
EDGE_WEIGHT = 2.0
THRESHOLD = 0.52
MIN_REGION_PIXELS = 10
IMAGE_COUNT = 5
GOLDEN_SEED = 7
GOLDEN_SAMPLE_STEP = 97

SOBEL_X = np.array([[-1, 0, 1], [-2, 0, 2], [-1, 0, 1]], dtype=np.float64)


def find_image(data_dir: Path, k: int) -> Path:
    for ext in ("jpg", "jpeg", "png"):
        path = data_dir / f"skin{k}.{ext}"
        if path.exists():
            return path
    raise FileNotFoundError(f"skin{k}.jpg/.png not found in {data_dir}")


def load_gray(path: Path) -> np.ndarray:
    """imresize(im2double(rgb2gray(imread(path))), [256 256])."""
    gray = Image.open(path).convert("L")
    resized = gray.convert("F").resize((IMAGE_SIZE, IMAGE_SIZE), Image.BICUBIC)
    return np.clip(np.asarray(resized, dtype=np.float64) / 255.0, 0.0, 1.0)


def load_mask(path: Path) -> np.ndarray:
    """imresize(mask, [256 256], 'nearest') > 0."""
    mask = Image.open(path).convert("L").resize((IMAGE_SIZE, IMAGE_SIZE), Image.NEAREST)
    return np.asarray(mask) > 0


def gaussian_blur(plane: np.ndarray, sigma: float) -> np.ndarray:
    """imgaussfilt: kernel size 2*ceil(2*sigma)+1, replicate padding."""
    radius = int(np.ceil(2 * sigma))
    offsets = np.arange(-radius, radius + 1)
    kernel = np.exp(-(offsets**2) / (2 * sigma**2))
    kernel /= kernel.sum()
    rows = ndimage.correlate1d(plane, kernel, axis=1, mode="nearest")
    return ndimage.correlate1d(rows, kernel, axis=0, mode="nearest")


def normalize(plane: np.ndarray) -> np.ndarray:
    """mat2gray: rescale to [0, 1]; a flat plane becomes all zeros."""
    low, high = plane.min(), plane.max()
    return np.zeros_like(plane) if high == low else (plane - low) / (high - low)


def sobel(plane: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    """imgradientxy(plane, 'sobel') with replicate padding."""
    gx = ndimage.correlate(plane, SOBEL_X, mode="nearest")
    gy = ndimage.correlate(plane, SOBEL_X.T, mode="nearest")
    return gx, gy


def run_pipeline(gray: np.ndarray) -> dict:
    smoothed = normalize(gaussian_blur(gray, SMOOTH_SIGMA))
    background = gaussian_blur(smoothed, BACKGROUND_SIGMA)
    probability = normalize(background - smoothed)
    gx, gy = sobel(smoothed)
    gradient = np.hypot(gx, gy)
    regularized = normalize(probability / (1 + EDGE_WEIGHT * gradient))
    thresholded = regularized >= THRESHOLD
    labels, count = ndimage.label(thresholded, structure=np.ones((3, 3)))
    sizes = ndimage.sum(thresholded, labels, range(1, count + 1))
    kept = np.isin(labels, 1 + np.flatnonzero(sizes >= MIN_REGION_PIXELS))
    mask = ndimage.binary_fill_holes(kept)
    px, py = sobel(regularized)
    return {
        "smoothed": smoothed,
        "background": background,
        "probability": probability,
        "gradient": gradient,
        "regularized": regularized,
        "thresholded": thresholded,
        "mask": mask,
        "r_diff": float(np.mean(px**2 + py**2)),
    }


def dice(predicted: np.ndarray, truth: np.ndarray) -> tuple[float, int, int, int]:
    tp = int(np.sum(predicted & truth))
    fp = int(np.sum(predicted & ~truth))
    fn = int(np.sum(~predicted & truth))
    return 2 * tp / (2 * tp + fp + fn), tp, fp, fn


def synthetic_skin() -> np.ndarray:
    """Shaded skin tone with two dark lesions, a ring lesion, a hair line and seeded noise."""
    y, x = np.mgrid[0:IMAGE_SIZE, 0:IMAGE_SIZE] / IMAGE_SIZE
    gray = 0.62 + 0.12 * x - 0.08 * y
    gray -= 0.45 * np.exp(-(((x - 0.40) / 0.045) ** 2 + ((y - 0.45) / 0.035) ** 2))
    gray -= 0.40 * np.exp(-(((x - 0.72) / 0.025) ** 2 + ((y - 0.70) / 0.03) ** 2))
    ring_radius = np.hypot(x - 0.25, y - 0.75)
    gray[(ring_radius > 0.035) & (ring_radius < 0.05)] -= 0.35
    gray[np.abs(y - 0.8 * x - 0.15) < 0.004] -= 0.12
    gray += np.random.default_rng(GOLDEN_SEED).normal(0, 0.02, gray.shape)
    return np.clip(gray, 0.0, 1.0)


def write_golden(golden_dir: Path) -> None:
    golden_dir.mkdir(parents=True, exist_ok=True)
    quantized = np.round(synthetic_skin() * 255).astype(np.uint8)
    Image.fromarray(quantized, mode="L").save(golden_dir / "input.pgm")

    result = run_pipeline(quantized.astype(np.float64) / 255.0)
    samples = range(0, IMAGE_SIZE * IMAGE_SIZE, GOLDEN_SAMPLE_STEP)
    expected = {
        "sample_step": GOLDEN_SAMPLE_STEP,
        "r_diff": result["r_diff"],
        "thresholded_pixel_count": int(result["thresholded"].sum()),
        "mask_pixel_count": int(result["mask"].sum()),
    }
    for stage in ("smoothed", "probability", "gradient", "regularized"):
        expected[stage] = [float(result[stage].flat[i]) for i in samples]
    expected["mask"] = "".join("1" if result["mask"].flat[i] else "0" for i in samples)
    (golden_dir / "expected.json").write_text(json.dumps(expected) + "\n")
    print(f"Golden fixture: mask pixels {expected['mask_pixel_count']}, R_diff {expected['r_diff']:.6f}")


def export_gray_dataset(data_dir: Path) -> None:
    """rgb2gray of each photo and binarized masks, at original size, as PGM."""
    gray_dir = data_dir / "gray"
    gray_dir.mkdir(exist_ok=True)
    for k in range(1, IMAGE_COUNT + 1):
        Image.open(find_image(data_dir, k)).convert("L").save(gray_dir / f"skin{k}.pgm")
        mask = np.asarray(Image.open(data_dir / f"mask{k}.png").convert("L")) > 0
        Image.fromarray(mask.astype(np.uint8) * 255).save(gray_dir / f"mask{k}.pgm")
    print(f"Grayscale dataset written to {gray_dir}")


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    data_dir, module_dir = Path(sys.argv[1]), Path(sys.argv[2])

    scores = []
    for k in range(1, IMAGE_COUNT + 1):
        result = run_pipeline(load_gray(find_image(data_dir, k)))
        score, tp, fp, fn = dice(result["mask"], load_mask(data_dir / f"mask{k}.png"))
        scores.append(score)
        print(f"image {k}: TP={tp} FP={fp} FN={fn} Dice={score:.4f} R_diff={result['r_diff']:.6f}")
    print(f"mean Dice: {np.mean(scores):.4f}  (paper, clean, NxD4S: 0.0888)")

    write_golden(module_dir / "src/test/resources/golden")
    export_gray_dataset(data_dir)


if __name__ == "__main__":
    main()
