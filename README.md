# NxD4S Android

Offline Android app for the NxD4S lesion-delineation pipeline: take a photo, see every
step of the pipeline, and get the final lesion mask. Everything runs on the device.

Research demo only. It is not a medical device and does not diagnose skin disease.

## Build

```
./gradlew assembleDebug
```

Requires JDK 17+ and an Android SDK with platform 36 (`ANDROID_HOME`).

## Pipeline

The app runs the final NxD4S pipeline from the paper's MATLAB code (Appendix B.12/B.13),
the one that produced the published results:

1. Grayscale, center crop, resize to 256 x 256
2. Gaussian blur, sigma 1.2, rescaled to [0, 1]
3. Local background: Gaussian blur, sigma 8
4. Lesion probability: background - smoothed, rescaled (darker than surroundings = lesion)
5. Edge strength: Sobel gradient magnitude of the smoothed image
6. Regularized probability: probability / (1 + 2 * edge strength), rescaled
7. Threshold at 0.52
8. Remove regions under 10 px (8-connected) and fill holes: the final mask

`R_diff` (the paper's differential-regularization term) is reported as the mean squared
Sobel gradient of the regularized probability map.

## Reference implementation

`reference/` holds a numpy/scipy version of the pipeline. It checks Dice against the
paper's reference masks and writes the golden fixture the Kotlin unit tests compare to.

```
cd reference
python -m venv .venv && .venv/bin/pip install -r requirements.txt
.venv/bin/python extract_from_pdf.py "<paper>.pdf" data   # or copy the original files into data/
.venv/bin/python nxd4s_reference.py data ../app
```

`data/` is git-ignored: the skin photos are participants' images and stay out of the repo.
