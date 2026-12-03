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

## Tests

```
./gradlew testDebugUnitTest
```

- `pipeline/*Test`: filters, clean-up, resize, and `GoldenPipelineTest`, which checks the
  Kotlin pipeline against the numpy reference.
- `paper/*Test`: the paper's findings.
  - `PaperWorkedExampleTest`, `PaperTablesTest`: the worked Image 2 computation, Table 4
    from Table 3, the regularized-vs-ablation comparison, and the Wilcoxon floor
    (p = 0.0625 is the smallest possible with five image pairs). No data needed.
  - `PaperCleanResultsTest`, `PaperNoiseRobustnessTest`: run the app's pipeline on the
    paper's five images. They need `reference/data/gray/` (see above) and are skipped
    without it.

What cannot be reproduced from the published MATLAB code:
- The lambda = 0 ablation masks: no script produces them, since lambda only weights the
  R_diff loss and never changes a mask. The tests check the paper's reported ablation
  numbers, not a re-run.
- Exact noisy-condition values: the noise scripts set no random seed. The tests average 5
  seeded runs and check the findings (retention, ordering) instead of each value.
- Clean recall and accuracy with the PDF-extracted images (0.61 / 0.62 vs 0.51 / 0.71);
  that test is `@Ignore`d until the team's original files are used.

## Storage

Everything stays on the phone; there is no backend and no network use.

- SQLite (Room, `nxd4s.db`): one `scans` row per scan with its metadata: time, source
  (camera or gallery), original photo size, working size, lesion pixels and coverage, R_diff.
  Schema exported to `app/schemas/`.
- Files: each scan's ten stage images as PNG in `files/scans/<uuid>/` (private app storage).
- Backup and device transfer are disabled for all app data, since the photos are health data.
