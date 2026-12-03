# NxD4S Android

Offline Android app for the NxD4S lesion-delineation method: take a photo, see every
step of the method, and get the final lesion mask. Everything runs on the device.

Research demo only. It is not a medical device and does not diagnose skin disease.

## Build

```
./gradlew assembleDebug
```

Requires JDK 17+ and an Android SDK with platform 36 (`ANDROID_HOME`).

## Method

The app runs the method of the paper's method section (eq. 2.1-2.10) and prototype deck,
using the feature code of the paper's MATLAB Appendix B.7 (`baseline_model.m`), the only
listing for that model:

1. Resize the whole photo to 256 x 256 (`imresize`: bicubic, antialiased, stretched, no crop)
2. Grayscale: Y = 0.2989 R + 0.5870 G + 0.1140 B (eq. 2.1)
3. Gaussian smoothing of Y, sigma 1.2 (eq. 2.4)
4. Gradient magnitude of the smoothed image, central differences (eq. 2.2)
5. Local contrast: Y minus a sigma 5 Gaussian blur of Y
6. Pixel-level logistic predictor over R, G, B, Y, smoothed Y, gradient magnitude and local
   contrast: P = sigmoid(w . features + b) (eq. 2.5-2.6). This is the lambda = 0 map.
7. Differential regularization: Gaussian smoothing of P, sigma 1.2. This is the lambda = 0.5 map.
8. Threshold at 0.50 (eq. 2.7): the final mask. There is no speck removal or hole filling.

`R_diff` (eq. 2.8), the mean squared Sobel gradient, is reported for the probability map
before and after step 7.

Deck steps that are not in the phone flow: the five-image dataset and leave-one-image-out
fitting (steps 1 and 9) are done offline in `reference/`, and Dice, IoU, precision and recall
(step 10) need a reference mask, so they are computed in `reference/` and the `paper/` tests.

Choices the paper does not settle:
- The regularization kernel. The paper says "fixed probability-map smoothing" and gives no
  kernel or code. A Gaussian with sigma 1.2 is assumed.
- The weights. The paper publishes no coefficients and has no final model, only five
  leave-one-out fits. The app ships one model fitted on all five images
  (`app/src/main/assets/nxd4s_weights.json`).
- Collinear features. Y is a linear mix of R, G and B, so the fit is rank-deficient. MATLAB
  `fitglm` zeroes one coefficient; the reference takes the minimum-norm solution. The
  predicted probabilities are the same.
- Noise parameters. Taken from Appendix B.13 (Gaussian variance level^2, salt-and-pepper
  density, speckle variance), applied to the resized image with a fixed seed.
- Photo decoding. The phone decodes large photos at a reduced size (short side 1024 px or
  more) before step 1, to save memory.

## Reference implementation

`reference/` holds a numpy/scipy version of the method. It fits the weights, runs the
paper's leave-one-image-out evaluation for all ten conditions, and writes the golden fixture
the Kotlin unit tests compare to.

```
cd reference
python -m venv .venv && .venv/bin/pip install -r requirements.txt
# put skin1..5.jpg and mask1..5.png in data/, or extract approximations from the paper:
.venv/bin/python extract_from_pdf.py "<paper>.pdf" data
.venv/bin/python nxd4s_reference.py data ../app
```

`data/` is git-ignored: the skin photos are participants' images and stay out of the repo.
The shipped weights were fitted on the team's original photos and on reference masks
extracted from the paper's Figure 4 (225 px panels), because the original mask files were
not available. Re-run the last command after replacing `data/mask*.png` to refit.

## Results against the paper

The stated method does not reproduce the paper's Table 3. Clean condition, mean over the
five held-out images:

| | Dice | IoU | Precision | Recall | Accuracy |
|---|---|---|---|---|---|
| App and reference, lambda = 0.5 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.9607 |
| Paper, lambda = 0.5 | 0.0888 | 0.0494 | 0.0518 | 0.5091 | 0.7107 |
| App and reference, lambda = 0 | 0.0000 | 0.0000 | 0.0000 | 0.0000 | 0.9596 |
| Paper, lambda = 0 | 0.0929 | 0.0515 | 0.0549 | 0.5786 | 0.7103 |

About 3% of the pixels are lesion, so a logistic model fitted on all pixels gives
probabilities that rarely reach 0.50. The held-out masks hold 0, 1404, 56, 311 and 0 pixels,
none of them on a lesion. The paper's numbers (recall 0.51, accuracy 0.71) need a model that
marks about a third of each image, which `fitglm` on all pixels does not do; the paper's
listings and text do not say what was done differently (Appendix B.8 samples equal numbers
of lesion and skin pixels, but for a different model). The nine noisy conditions give the
same picture; the reference prints them next to Table 3.

### Why no version of the app can match Table 3 or Table 6

Checked by re-implementing each Appendix B script in numpy on the five photos (MATLAB was
not run; the scripts are in `../matlab/`).

No published script produces Table 3 or Table 6:
- B.13 (`nxd4s_segmentation_metrics.m`), the only script that scores all ten conditions,
  compares an Otsu threshold with the hand-built score this app used before
  (`contrast / (1 + 2 x edge)`, threshold 0.52). It has no logistic predictor, no lambda and
  no accuracy, all of which Table 3 reports.
- In B.9-B.11, lambda only weights a loss number. The mask is
  `1 - mat2gray(imgaussfilt(gray, 1.2)) >= 0.50` for every lambda, so these scripts cannot
  give different lambda = 0 and lambda = 0.5 results. Table 6 shows them differing (image 1
  Dice 0.0109 vs 0.0320, image 5 recall 0.0323 vs 0.3548).
- B.11's convergence curve is drawn from a formula (`finalLoss = initialLoss * 0.18` with
  an exponential decay), not from training.

No script reproduces Table 6 image by image (clean, Dice):

| Image | Table 6, lambda = 0.5 | B.13 score | B.9 dark-pixel mask | This app |
|---|---|---|---|---|
| 1 | 0.0109 | 0.1509 | 0.4018 | 0.0000 |
| 2 | 0.2374 | 0.1067 | 0.2267 | 0.0000 |
| 3 | 0.0139 | 0.0394 | 0.0125 | 0.0000 |
| 4 | 0.1816 | 0.1372 | 0.1707 | 0.0000 |
| 5 | 0.0001 | 0.0011 | 0.0022 | 0.0000 |

B.13's mean Dice (0.0870) is close to Table 3's 0.0888, but the per-image values are not,
so that closeness is a coincidence of averages.

The reference masks differ from the ones the paper scored against. Solving Table 6's
precision, recall and accuracy for each lesion's size:

| Image | Lesion pixels in the paper | Mask here (from Figure 4) |
|---|---|---|
| 1 | about 1,744 | 4,737 |
| 2 | 3,144 (matches the worked example) | 2,591 |
| 3 | about 133 | 156 |
| 4 | about 5,849 | 2,729 |
| 5 | about 30 | 34 |

Images 1 and 4 differ by a factor of 2 to 3, which neither the 225 px figure crop nor
numpy-vs-MATLAB differences explain, and no reordering of the masks fixes it.

Matching the paper needs two things from its authors: the script that produced Table 3 and
Table 6, and the original `mask1..5.png` files.

## Tests

```
./gradlew testDebugUnitTest
```

- `pipeline/*Test`: filters, resize, and `GoldenPipelineTest`, which checks the Kotlin
  pipeline against the numpy reference to 1e-9 with the shipped weights.
- `paper/*Test`: the paper's findings.
  - `PaperWorkedExampleTest`, `PaperTablesTest`: the worked Image 2 computation, Table 4
    from Table 3, the regularized-vs-ablation comparison, and the Wilcoxon floor
    (p = 0.0625 is the smallest possible with five image pairs). No data needed.
  - `PaperCleanResultsTest`: the leave-one-image-out evaluation on the paper's five images
    with the app's pipeline. It checks that the app's masks have the pixel counts the
    reference got, and that regularization lowers R_diff. The two Table 3 comparisons are
    `@Ignore`d with the measured values. Needs `reference/data/rgb/` (see above) and is
    skipped without it.

## Storage

Everything stays on the phone; there is no backend and no network use.

- SQLite (Room, `nxd4s.db`): one `scans` row per scan with its metadata: time, source
  (camera or gallery), original photo size, working size, lesion pixels and coverage, and
  R_diff before and after regularization.
  Schema exported to `app/schemas/`.
- Files: each scan's nine stage images as PNG in `files/scans/<uuid>/` (private app storage).
- Backup and device transfer are disabled for all app data, since the photos are health data.
