"""Reference implementation of the NxD4S method, used to fit the app's weights and check the app.

Follows the paper's method section (eq. 2.1-2.10) and its only code for that model,
Appendix B.7 (baseline_model.m): a pixel-level logistic predictor over seven features,
fitted leave-one-image-out, thresholded at 0.50. The lambda = 0.5 configuration smooths the
probability map before thresholding; the paper gives no kernel for that step, so a Gaussian
with sigma 1.2 is assumed.

Two departures from B.7, because the method as written finds no lesion (mean Dice 0.000):
- The fit weights lesion and skin pixels equally. Only about 3% of pixels are lesion, so an
  unweighted fit keeps almost every probability below 0.50.
- Local contrast subtracts a sigma 30 blur instead of sigma 5. At sigma 5 it only reacts at
  a lesion's edge; at sigma 30 it measures "darker than the surrounding skin" across the
  whole lesion, which is what separates a mole from red skin such as lips.
- After thresholding, regions touching the image border are dropped, regions smaller than
  20% of the largest remaining one are dropped, and holes are filled. Lips, shadows and
  dressing edges reach the border; a photographed lesion sits inside the frame.

1. Leave-one-image-out evaluation on the clean images and nine seeded noise conditions,
   printed next to the paper's Table 3.
2. Writes the weights the app ships (fitted on every image) and the leave-one-out weight
   sets the Kotlin paper tests use.
3. Writes a golden fixture (synthetic RGB input plus the outputs computed here), so the
   Kotlin unit tests check that the app matches. The input is synthetic so no participant
   photo ends up in the repo.
4. Writes <data-dir>/rgb/skin{k}.ppm, mask{k}.pgm and expected.json, the dataset the Kotlin
   paper tests read (PPM/PGM, because Android unit tests have no PNG/JPEG decoder).

Usage: python nxd4s_reference.py <data-dir> <app-module-dir>
<data-dir> holds skin1..N (.jpg or .png) and mask1..N.png. Images 1-5 are the paper's;
any after them are added photos, used for fitting and scored leave-one-out like the rest.
"""

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

IMAGE_SIZE = 256
SMOOTH_SIGMA = 1.2
CONTRAST_SIGMA = 30.0  # B.7 uses 5; see the module docstring
REGULARIZATION_SIGMA = 1.2  # assumed: the paper names the step but gives no kernel
THRESHOLD = 0.50
MIN_REGION_FRACTION = 0.2  # of the largest region; not in the paper
PAPER_IMAGE_COUNT = 5  # skin1..5 are the paper's; later ones are added photos
NOISE_SEED = 1
GOLDEN_SEED = 7
GOLDEN_SAMPLE_STEP = 97
MAX_FIT_ITERATIONS = 100

FEATURE_NAMES = ["R", "G", "B", "Y", "smoothY", "gradientMag", "localContrast"]
GRAY_WEIGHTS = np.array([0.298936021293775, 0.587043074451121, 0.114020904255103])
SOBEL_X = np.array([[-1, 0, 1], [-2, 0, 2], [-1, 0, 1]], dtype=np.float64)

# (family, level) in Table 3 order. Noise definitions follow Appendix B.13.
CONDITIONS = [("clean", 0.0)] + [
    (family, level) for family in ("gaussian", "salt-pepper", "speckle") for level in (0.05, 0.10, 0.20)
]
# Table 3 means: Dice, IoU, precision, recall, accuracy.
TABLE_3 = {
    0.5: [
        (0.0888, 0.0494, 0.0518, 0.5091, 0.7107), (0.1235, 0.0693, 0.0765, 0.7540, 0.7178),
        (0.1258, 0.0700, 0.0778, 0.7813, 0.7065), (0.1169, 0.0650, 0.0676, 0.8314, 0.6257),
        (0.1005, 0.0546, 0.0567, 0.6713, 0.6584), (0.1134, 0.0626, 0.0674, 0.6812, 0.6751),
        (0.0819, 0.0441, 0.0452, 0.6423, 0.6013), (0.0999, 0.0551, 0.0641, 0.7206, 0.6070),
        (0.0911, 0.0499, 0.0533, 0.7656, 0.5784), (0.1290, 0.0720, 0.0761, 0.8384, 0.6713),
    ],
    0.0: [
        (0.0929, 0.0515, 0.0549, 0.5786, 0.7103), (0.1146, 0.0638, 0.0704, 0.7123, 0.6998),
        (0.1191, 0.0659, 0.0730, 0.7553, 0.6896), (0.1131, 0.0626, 0.0653, 0.8232, 0.6116),
        (0.0972, 0.0528, 0.0548, 0.6649, 0.6475), (0.1062, 0.0583, 0.0626, 0.6007, 0.6621),
        (0.0822, 0.0444, 0.0455, 0.6378, 0.5905), (0.0981, 0.0539, 0.0623, 0.7225, 0.6013),
        (0.0896, 0.0489, 0.0521, 0.7756, 0.5757), (0.1196, 0.0662, 0.0698, 0.8281, 0.6553),
    ],
}


def dataset_size(data_dir: Path) -> int:
    """Number of consecutive skin{k} + mask{k} pairs from k = 1 (at least the paper's five)."""
    k = 0
    while (data_dir / f"mask{k + 1}.png").exists() and any(
        (data_dir / f"skin{k + 1}.{ext}").exists() for ext in ("jpg", "jpeg", "png")
    ):
        k += 1
    if k < PAPER_IMAGE_COUNT:
        raise FileNotFoundError(f"Need skin1..{PAPER_IMAGE_COUNT} and mask1..{PAPER_IMAGE_COUNT} in {data_dir}")
    return k


def find_image(data_dir: Path, k: int) -> Path:
    for ext in ("jpg", "jpeg", "png"):
        path = data_dir / f"skin{k}.{ext}"
        if path.exists():
            return path
    raise FileNotFoundError(f"skin{k}.jpg/.png not found in {data_dir}")


def cubic(x: np.ndarray) -> np.ndarray:
    """Keys cubic convolution kernel, a = -0.5 (MATLAB imresize 'bicubic')."""
    t = np.abs(x)
    near = (1.5 * t - 2.5) * t * t + 1
    far = ((-0.5 * t + 2.5) * t - 4) * t + 2
    return np.where(t <= 1, near, np.where(t < 2, far, 0.0))


def resize_matrix(in_size: int, out_size: int) -> np.ndarray:
    """imresize weights for one axis: the kernel widens when shrinking, edges replicate."""
    scale = out_size / in_size
    kernel_scale = min(scale, 1.0)
    support = 2.0 / kernel_scale
    matrix = np.zeros((out_size, in_size))
    for o in range(out_size):
        center = (o + 0.5) / scale - 0.5
        taps = np.arange(int(np.floor(center - support)), int(np.ceil(center + support)) + 1)
        weights = cubic(kernel_scale * (center - taps))
        np.add.at(matrix[o], np.clip(taps, 0, in_size - 1), weights / weights.sum())
    return matrix


def resize(plane: np.ndarray, height: int, width: int) -> np.ndarray:
    """imresize(plane, [height width]) on doubles: bicubic, antialiased, no clamping."""
    rows = plane if plane.shape[1] == width else plane @ resize_matrix(plane.shape[1], width).T
    return rows if plane.shape[0] == height else resize_matrix(plane.shape[0], height) @ rows


def load_rgb(path: Path) -> np.ndarray:
    """imresize(im2double(imread(path)), [256 256]): the whole photo, stretched."""
    pixels = np.asarray(Image.open(path).convert("RGB"), dtype=np.float64) / 255.0
    return np.stack([resize(pixels[:, :, c], IMAGE_SIZE, IMAGE_SIZE) for c in range(3)], axis=2)


def load_mask(path: Path) -> np.ndarray:
    """imresize(mask, [256 256]) > 0.5 on the 8-bit mask, as B.7 does."""
    levels = np.asarray(Image.open(path).convert("L"), dtype=np.float64)
    return np.round(resize(levels, IMAGE_SIZE, IMAGE_SIZE)) > 0.5


def gaussian_blur(plane: np.ndarray, sigma: float) -> np.ndarray:
    """imgaussfilt: kernel size 2*ceil(2*sigma)+1, replicate padding."""
    radius = int(np.ceil(2 * sigma))
    offsets = np.arange(-radius, radius + 1)
    kernel = np.exp(-(offsets**2) / (2 * sigma**2))
    kernel /= kernel.sum()
    rows = ndimage.correlate1d(plane, kernel, axis=1, mode="nearest")
    return ndimage.correlate1d(rows, kernel, axis=0, mode="nearest")


def sobel(plane: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    """imgradientxy(plane, 'sobel') with replicate padding."""
    gx = ndimage.correlate(plane, SOBEL_X, mode="nearest")
    gy = ndimage.correlate(plane, SOBEL_X.T, mode="nearest")
    return gx, gy


def r_diff(probability: np.ndarray) -> float:
    """Eq. 2.8: mean squared gradient of a probability map."""
    px, py = sobel(probability)
    return float(np.mean(px**2 + py**2))


def feature_planes(rgb: np.ndarray) -> dict:
    """The seven feature planes of B.7, in FEATURE_NAMES order."""
    gray = rgb @ GRAY_WEIGHTS
    smoothed = gaussian_blur(gray, SMOOTH_SIGMA)
    iy, ix = np.gradient(smoothed)  # central differences, one-sided at the borders
    return {
        "R": rgb[:, :, 0],
        "G": rgb[:, :, 1],
        "B": rgb[:, :, 2],
        "Y": gray,
        "smoothY": smoothed,
        "gradientMag": np.hypot(ix, iy),
        "localContrast": gray - gaussian_blur(gray, CONTRAST_SIGMA),
    }


def feature_matrix(rgb: np.ndarray) -> np.ndarray:
    planes = feature_planes(rgb)
    return np.stack([planes[name].ravel() for name in FEATURE_NAMES], axis=1)


def sigmoid(z: np.ndarray) -> np.ndarray:
    return 1.0 / (1.0 + np.exp(-z))


def fit_logistic(features: np.ndarray, labels: np.ndarray) -> tuple[np.ndarray, float]:
    """Logistic regression by iteratively reweighted least squares, with balanced classes.

    As fitglm(X, y, 'Distribution','binomial','Link','logit','Weights',w), where w gives the
    lesion pixels and the skin pixels half the total weight each. Y is a linear mix of R, G
    and B, so the fit is rank-deficient. MATLAB zeroes one coefficient; this takes the
    minimum-norm solution. The predictions are the same.
    """
    positive_share = labels.mean()
    class_weight = np.where(labels == 1, 0.5 / positive_share, 0.5 / (1 - positive_share))
    design = np.column_stack([np.ones(len(features)), features])
    beta = np.zeros(design.shape[1])
    for _ in range(MAX_FIT_ITERATIONS):
        eta = design @ beta
        mu = sigmoid(eta)
        variance = np.maximum(mu * (1 - mu), 1e-12)
        root = np.sqrt(variance * class_weight)
        target = eta + (labels - mu) / variance
        updated = np.linalg.lstsq(design * root[:, None], target * root, rcond=None)[0]
        converged = np.max(np.abs(updated - beta)) < 1e-9 * max(1.0, np.max(np.abs(updated)))
        beta = updated
        if converged:
            break
    return beta[1:], float(beta[0])


def clean_up(mask: np.ndarray) -> np.ndarray:
    """Drops 8-connected regions touching the border or under MIN_REGION_FRACTION of the
    largest remaining region, then fills holes (imfill 'holes', 4-connected background)."""
    labels, count = ndimage.label(mask, structure=np.ones((3, 3)))
    border = np.unique(np.concatenate([labels[0], labels[-1], labels[:, 0], labels[:, -1]]))
    sizes = ndimage.sum(mask, labels, range(1, count + 1))
    sizes[border[border > 0] - 1] = 0
    if sizes.size == 0 or sizes.max() == 0:
        return np.zeros_like(mask)
    kept = np.isin(labels, 1 + np.flatnonzero((sizes > 0) & (sizes >= MIN_REGION_FRACTION * sizes.max())))
    return ndimage.binary_fill_holes(kept)


def run_pipeline(rgb: np.ndarray, weights: np.ndarray, intercept: float) -> dict:
    planes = feature_planes(rgb)
    logit = sum(w * planes[name] for w, name in zip(weights, FEATURE_NAMES)) + intercept
    probability = sigmoid(logit)
    regularized = gaussian_blur(probability, REGULARIZATION_SIGMA)
    return {
        **planes,
        "probability": probability,
        "regularized": regularized,
        "thresholded": regularized >= THRESHOLD,
        "ablation_mask": clean_up(probability >= THRESHOLD),
        "mask": clean_up(regularized >= THRESHOLD),
        "r_diff_raw": r_diff(probability),
        "r_diff": r_diff(regularized),
    }


def metrics(predicted: np.ndarray, truth: np.ndarray) -> tuple[float, float, float, float, float]:
    """Dice, IoU, precision, recall, accuracy."""
    tp = int(np.sum(predicted & truth))
    fp = int(np.sum(predicted & ~truth))
    fn = int(np.sum(~predicted & truth))
    tn = predicted.size - tp - fp - fn
    return (
        2 * tp / (2 * tp + fp + fn),
        tp / (tp + fp + fn),
        tp / (tp + fp) if tp + fp else 0.0,
        tp / (tp + fn),
        (tp + tn) / predicted.size,
    )


def add_noise(rgb: np.ndarray, family: str, level: float, rng: np.random.Generator) -> np.ndarray:
    """imnoise on the resized double image, with B.13's parameters, clipped to [0, 1]."""
    if family == "clean":
        return rgb
    if family == "gaussian":
        noisy = rgb + rng.normal(0.0, level, rgb.shape)  # variance level^2
    elif family == "speckle":
        noisy = rgb + rgb * rng.uniform(-1, 1, rgb.shape) * np.sqrt(3 * level)  # variance level
    else:  # salt & pepper: `level` is the share of affected values
        draw = rng.uniform(size=rgb.shape)
        noisy = np.where(draw < level / 2, 0.0, np.where(draw < level, 1.0, rgb))
    return np.clip(noisy, 0.0, 1.0)


def leave_one_out(images: list, masks: list) -> tuple[list, dict, list]:
    """Fits on all images but one and scores that one, for each image.

    Returns the fits, the metrics per lambda, and the predicted pixel counts per image as
    (lambda = 0.5, lambda = 0).
    """
    features = [feature_matrix(image) for image in images]
    fits, scores, predicted = [], {0.5: [], 0.0: []}, []
    for held_out in range(len(images)):
        train = [k for k in range(len(images)) if k != held_out]
        weights, intercept = fit_logistic(
            np.vstack([features[k] for k in train]),
            np.concatenate([masks[k].ravel() for k in train]).astype(np.float64),
        )
        fits.append((weights, intercept))
        result = run_pipeline(images[held_out], weights, intercept)
        scores[0.5].append(metrics(result["mask"], masks[held_out]))
        scores[0.0].append(metrics(result["ablation_mask"], masks[held_out]))
        predicted.append((int(result["mask"].sum()), int(result["ablation_mask"].sum())))
    return fits, scores, predicted


def evaluate(images: list, masks: list) -> tuple[list, list, list]:
    """Prints the leave-one-out means for all ten conditions beside Table 3.

    The means beside Table 3 are over the paper's five images; with added photos, the mean
    over every image follows. Returns the clean-condition fits, predicted pixel counts and lambda = 0.5 metrics.
    """
    rng = np.random.default_rng(NOISE_SEED)
    clean_fits, clean_predicted, clean_scores = [], [], []
    print("Leave-one-image-out means: Dice IoU precision recall accuracy (paper's Table 3 in brackets)")
    for index, (family, level) in enumerate(CONDITIONS):
        noisy = [add_noise(image, family, level, rng) for image in images]
        fits, scores, predicted = leave_one_out(noisy, masks)
        if family == "clean":
            clean_fits, clean_predicted, clean_scores = fits, predicted, scores[0.5]
            print("  clean, predicted lesion pixels per image (lambda=0.5, lambda=0):", predicted)
            for lam in (0.5, 0.0):
                for k, row in enumerate(scores[lam], start=1):
                    print(f"  clean, lambda={lam}, image {k}: " + " ".join(f"{v:.4f}" for v in row))
        for lam in (0.5, 0.0):
            mean = np.mean(scores[lam][:PAPER_IMAGE_COUNT], axis=0)
            pairs = " ".join(f"{m:.4f} [{p:.4f}]" for m, p in zip(mean, TABLE_3[lam][index]))
            line = f"lambda={lam} {family:11s} {level:4.0%}: {pairs}"
            if len(images) > PAPER_IMAGE_COUNT:
                line += f" | all {len(images)}: " + " ".join(f"{m:.4f}" for m in np.mean(scores[lam], axis=0))
            print(line)
    return clean_fits, clean_predicted, clean_scores


def weights_json(weights: np.ndarray, intercept: float) -> dict:
    return {"weights": [float(w) for w in weights], "intercept": intercept}


def synthetic_skin() -> np.ndarray:
    """Shaded skin with two reddish-dark lesions, a ring lesion, a hair line and seeded noise, as 8-bit RGB."""
    y, x = np.mgrid[0:IMAGE_SIZE, 0:IMAGE_SIZE] / IMAGE_SIZE
    skin = 0.62 + 0.12 * x - 0.08 * y
    lesion = 0.45 * np.exp(-(((x - 0.40) / 0.045) ** 2 + ((y - 0.45) / 0.035) ** 2))
    lesion += 0.40 * np.exp(-(((x - 0.72) / 0.025) ** 2 + ((y - 0.70) / 0.03) ** 2))
    ring_radius = np.hypot(x - 0.25, y - 0.75)
    lesion[(ring_radius > 0.035) & (ring_radius < 0.05)] += 0.35
    hair = 0.12 * (np.abs(y - 0.8 * x - 0.15) < 0.004)
    skin_tint = np.array([1.15, 0.92, 0.80])  # skin: more red than blue
    lesion_loss = np.array([0.6, 1.3, 0.9])  # lesions lose green most, so they look reddish-dark
    rgb = (skin - hair)[:, :, None] * skin_tint - lesion[:, :, None] * lesion_loss
    rgb += np.random.default_rng(GOLDEN_SEED).normal(0, 0.02, rgb.shape)
    return np.round(np.clip(rgb, 0.0, 1.0) * 255).astype(np.uint8)


def resize_pattern(width: int, height: int) -> np.ndarray:
    """A deterministic test image the Kotlin test rebuilds from the same formula."""
    y, x = np.mgrid[0:height, 0:width]
    return ((x * 7 + y * 13) % 32) / 31.0


def write_golden(golden_dir: Path, weights: np.ndarray, intercept: float) -> None:
    golden_dir.mkdir(parents=True, exist_ok=True)
    for stale in golden_dir.glob("input.pgm"):
        stale.unlink()
    quantized = synthetic_skin()
    Image.fromarray(quantized, mode="RGB").save(golden_dir / "input.ppm")

    result = run_pipeline(quantized.astype(np.float64) / 255.0, weights, intercept)
    samples = range(0, IMAGE_SIZE * IMAGE_SIZE, GOLDEN_SAMPLE_STEP)
    expected = {
        "sample_step": GOLDEN_SAMPLE_STEP,
        "r_diff_raw": result["r_diff_raw"],
        "r_diff": result["r_diff"],
        "ablation_mask_pixel_count": int(result["ablation_mask"].sum()),
        "thresholded_pixel_count": int(result["thresholded"].sum()),
        "mask_pixel_count": int(result["mask"].sum()),
    }
    for stage in ("Y", "smoothY", "gradientMag", "localContrast", "probability", "regularized"):
        expected[stage] = [float(result[stage].flat[i]) for i in samples]
    expected["mask"] = "".join("1" if result["mask"].flat[i] else "0" for i in samples)
    # imresize parity: shrink 100 x 60 to 16 x 16 and enlarge it to 128 x 96.
    pattern = resize_pattern(100, 60)
    expected["resize_shrink"] = resize(pattern, 16, 16).ravel().tolist()
    expected["resize_enlarge_row_40"] = resize(pattern, 96, 128)[40].tolist()
    (golden_dir / "expected.json").write_text(json.dumps(expected) + "\n")
    print(f"Golden fixture: mask pixels {expected['mask_pixel_count']}, R_diff {expected['r_diff']:.6f}")


def export_dataset(data_dir: Path, masks: list, predicted: list, scores: list) -> None:
    """Each photo as PPM and each mask as PGM, at original size, for the Kotlin paper tests.

    expected.json holds this script's pixel counts on the clean images, which the Kotlin
    pipeline must reproduce with the same leave-one-out weights.
    """
    rgb_dir = data_dir / "rgb"
    rgb_dir.mkdir(exist_ok=True)
    dice_scores = [row[0] for row in scores]
    recall_scores = [row[3] for row in scores]
    for stale in rgb_dir.glob("*.p?m"):
        stale.unlink()
    for k in range(1, len(masks) + 1):
        Image.open(find_image(data_dir, k)).convert("RGB").save(rgb_dir / f"skin{k}.ppm")
        Image.open(data_dir / f"mask{k}.png").convert("L").save(rgb_dir / f"mask{k}.pgm")
    expected = {
        "truth_pixels": [int(mask.sum()) for mask in masks],
        "mean_dice": float(np.mean(dice_scores)),
        "mean_recall": float(np.mean(recall_scores)),
        "mask_pixels": [regularized for regularized, _ in predicted],
        "ablation_mask_pixels": [ablation for _, ablation in predicted],
    }
    (rgb_dir / "expected.json").write_text(json.dumps(expected) + "\n")
    print(f"Dataset written to {rgb_dir}")


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    data_dir, module_dir = Path(sys.argv[1]), Path(sys.argv[2])

    count = dataset_size(data_dir)
    images = [load_rgb(find_image(data_dir, k)) for k in range(1, count + 1)]
    masks = [load_mask(data_dir / f"mask{k}.png") for k in range(1, count + 1)]
    print("Reference lesion pixels per image:", [int(mask.sum()) for mask in masks])

    clean_fits, clean_predicted, clean_scores = evaluate(images, masks)
    loo_path = module_dir / "src/test/resources/paper/loo_weights.json"
    loo_path.parent.mkdir(parents=True, exist_ok=True)
    loo_path.write_text(json.dumps([weights_json(w, b) for w, b in clean_fits], indent=1) + "\n")

    # The app's model: the same fit on every image. The paper has no final model, only
    # the five leave-one-out fits, so this choice is the app's.
    weights, intercept = fit_logistic(
        np.vstack([feature_matrix(image) for image in images]),
        np.concatenate([mask.ravel() for mask in masks]).astype(np.float64),
    )
    shipped = {"features": FEATURE_NAMES, **weights_json(weights, intercept)}
    assets = module_dir / "src/main/assets"
    assets.mkdir(parents=True, exist_ok=True)
    (assets / "nxd4s_weights.json").write_text(json.dumps(shipped, indent=1) + "\n")
    print("Shipped weights:", dict(zip(FEATURE_NAMES, np.round(weights, 4))), "intercept", round(intercept, 4))

    write_golden(module_dir / "src/test/resources/golden", weights, intercept)
    export_dataset(data_dir, masks, clean_predicted, clean_scores)


if __name__ == "__main__":
    main()
