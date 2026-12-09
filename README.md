# Fishermen Community Survey — Native Android App

## Version 1.3.0 — freeform signature crop

The signature review screen uses a WhatsApp-style freeform crop window. Drag inside the selection to move it; drag any corner or edge handle to resize it; drag outside the selection to draw a new crop rectangle. The crop has no fixed aspect ratio. The selected region is applied to the real captured or gallery-selected signature before insertion into the PDF.

## Version 1.2.0 update

- Updated launcher icon with the supplied Socio-Economic Survey artwork; the same artwork appears only on the startup splash screen inside the app.
- Added signature image selection from the device gallery as an alternative to the CameraX capture flow.
- Added manual crop controls for the cleaned signature (left, right, top and bottom) with apply/reset actions; the generated signature remains based on the user's real image.
- District defaults to **Purba Medinipur** for each new survey and remains editable.
- Removed visible "OFFLINE" status badges and labels.
- App version: 1.2.0 (version code 3).

## Interface refresh — version 1.1

The Android interface now uses the supplied survey logo and a coordinated navy, blue, cyan and gold visual theme. The home screen provides a clear create-survey action, local document count, storage destination and offline/privacy information. Questionnaire sections and household-member entries use collapsible cards so the form is easier to navigate on a phone without removing source fields. Camera capture, signature review and PDF preview have consistent headers, clearer states and larger touch targets. PDF content remains the original monochrome two-page layout.

A Kotlin / Jetpack Compose Android application for filling the supplied **Socio-economic Survey Questionnaire of Fishermen Community** and generating an offline, black-and-white, two-page PDF.

Repository: <https://github.com/f08530621-ux/Fishermen-Community-Survey-v1>

## Reference document inspected

The supplied `sample_SD.pdf` is a two-page portrait questionnaire. The app recreates its fields and section order rather than placing a flattened screenshot behind the form:

- **Page 1:** questionnaire title and schedule details; Section A respondent/location profile; Section B ten household-member rows and activity codes; Section C women's participation and livelihood; Section D craft/boat ownership and use.
- **Page 2:** Section D continued (six fishing-gear rows); Section E fishing operations, catch and marketing; Section F annual income, expenditure and credit; Section G housing, amenities and schemes; Section H problems/suggestions and the two sign-off areas.
- **Sign-off areas:** respondent signature/thumb impression and investigator signature/date are separate. Both signature images are captured independently.

The output is drawn as vector text, borders and tables on two fixed-size portrait pages. It is monochrome, has no watermark, and does not add a developer credit to the PDF.

## Implemented workflow

1. Fill the questionnaire on the device. The screen exposes the original field groups, including ten household-member records, craft rows, gear rows and the checkbox groups.
2. At each sign-off field, open the in-app CameraX capture screen and photograph a real handwritten signature on plain white paper.
3. Review the processed image. The on-device processor uses EXIF orientation correction, local-background contrast subtraction, automatic cropping and an adjustable sensitivity value. The user can apply an adjustment or retake the photograph.
4. Generate and inspect the PDF preview. The renderer produces two pages; the preview checks that two pages were rendered before enabling Save.
5. Save through Android's Storage Access Framework. Choose Downloads or another folder in the system folder picker. The selected destination is remembered with Android's persisted URI permission.
6. Reopen local generated documents from the app's history.

The app requests camera access only. It does not request broad storage access, use network APIs, upload documents, or rely on cloud storage for the main workflow. After installation, form entry, signature processing, PDF rendering and file saving are local operations. The initial Gradle build does need internet access to resolve dependencies.

## Project map

```text
app/src/main/java/com/sudiptadas/fishermensurvey/
  MainActivity.kt             App navigation, validation, generation and save workflow
  SurveyFormScreen.kt         Questionnaire fields and mobile form UI
  SignatureCameraScreen.kt    CameraX capture and signature review UI
  SignatureProcessor.kt       Offline signature image cleanup
  PdfGenerator.kt             Two-page monochrome PDF drawing
  PdfTemplate.kt              Page size and signature placement configuration
  DocumentStore.kt            Sequential naming, SAF output and local history
  PdfPreviewScreen.kt         PDF rendering and preview
```

### Updating the template later

- Change field labels, options or add/remove input controls in `SurveyFormScreen.kt`.
- Keep the `fields` keys consistent with `PdfGenerator.kt`; those keys map form responses to their exact PDF locations.
- Adjust page dimensions and the two signature rectangles in `PdfTemplate.kt`.
- Adjust the vector layout, table widths, row heights and page content in `PdfGenerator.kt`.
- Add a matching instrumentation test when changing page count, signature processing or PDF output.

A newly supplied source PDF is not dynamically imported at runtime in this version. A revised source schedule requires updating the form/PDF template code and re-running the workflow tests. The existing template is already two pages, so no source content has been dropped to satisfy the page limit.

## Direct APK download

After the GitHub Actions build and emulator tests pass, the latest installable APK is published on the Releases page.

- [Download latest APK](https://github.com/f08530621-ux/Fishermen-Community-Survey-v1/releases/latest/download/Fishermen-Community-Survey.apk)
- [All APK releases and checksums](https://github.com/f08530621-ux/Fishermen-Community-Survey-v1/releases)

The direct-download link becomes active only after a successful release build.

## Build and install

**Requirements:** Android Studio with Android Gradle Plugin 9.5-compatible support, JDK 17, Android SDK Platform 36 and Build Tools 36.0.0.

Open this repository folder in Android Studio and allow Gradle sync to finish. The included `gradlew` / `gradlew.bat` scripts bootstrap the pinned Gradle 9.6.0 distribution on first use.

Build a debug APK from the project root:

```bash
./gradlew assembleDebug
```

Windows:

```bat
gradlew.bat assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install from a connected device with USB debugging enabled:

```bash
./gradlew installDebug
```

Or copy `app-debug.apk` to the Android phone and open it to install (Android may ask you to allow installation from that source).

## Tests and verification

An Android instrumentation test is included at `app/src/androidTest/java/com/sudiptadas/fishermensurvey/SurveyWorkflowInstrumentedTest.kt`. It checks signature-image cropping using a synthetic ink stroke and verifies that PDF generation renders exactly two pages.

Run the checks from Android Studio or a command line with Android SDK Platform 36 installed:

```bash
./gradlew assembleDebug
./gradlew lint
./gradlew connectedDebugAndroidTest
```

The project source was published to GitHub, but a successful Android Gradle build and emulator/device test have **not yet been verified** in this delivery environment. The connected camera workflow and Android folder picker still require testing on the intended physical phone. Do not use the app for field collection until those checks have passed.

## Dependencies

- Kotlin (AGP built-in Kotlin support) and Jetpack Compose Material 3 for native UI.
- CameraX 1.6.2 for camera preview and still-image capture.
- Android `PdfDocument` and `PdfRenderer` for offline PDF creation and preview.
- Android Storage Access Framework with AndroidX DocumentFile for user-selected folders.
- AndroidX ExifInterface for image orientation metadata.

No OpenCV binary is required. Signature cleaning is implemented with Android bitmap processing to keep the app self-contained; it is an image cleanup aid, not a forensic authentication system. Users must visually confirm each image represents the original paper signature.

## Known scope and limitations

- The questionnaire itself is the fixed supplied two-page template; blank responses remain blank rather than being guessed or auto-filled.
- `Respondent Name` and survey `Date`, plus both signature captures, are required before PDF generation. Other questionnaire fields may be left blank where not applicable.
- Signature extraction works best with dark ink, white unlined paper, a tightly framed signature and even light. It can mistake unrelated dark marks for ink if other writing or objects are in the frame; crop/cleaning review is therefore mandatory.
- A phone camera capture cannot prove the signer’s identity or consent. The app only embeds the real captured image.
- App history retains private local PDF copies. Clearing app data or uninstalling removes those copies; separately saved PDFs in the selected device folder remain outside the app's private storage.
- A software project cannot be guaranteed crash-free on every Android device. Use the CI result and test camera/save behavior on the intended field phones before deployment.

## Attribution shown in the app

The bottom footer is split across two lines:

**DEVELOPED BY**  
**MR. SUDIPTA DAS**
