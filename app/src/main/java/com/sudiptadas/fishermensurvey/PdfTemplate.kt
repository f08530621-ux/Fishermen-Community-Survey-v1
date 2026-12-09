package com.sudiptadas.fishermensurvey

import android.graphics.RectF

/**
 * Geometry used by the existing two-page monochrome questionnaire renderer.
 * Coordinates are PDF points on a 595 x 842 A4 page.
 *
 * The original public constants are retained for compatibility with
 * PdfGenerator. Signature rectangles are derived from those same anchors,
 * so the existing renderer and any callers continue to share one geometry.
 */
object PdfTemplate {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val CONTENT_LEFT = 42f
    const val CONTENT_WIDTH = 511f

    const val SIGNATURE_BOX_TOP = 603f
    const val SIGNATURE_BOX_BOTTOM = 664f
    const val RESPONDENT_SIGNATURE_X = 47f
    const val RESPONDENT_SIGNATURE_Y = 619f
    const val RESPONDENT_SIGNATURE_WIDTH = 245f
    const val RESPONDENT_SIGNATURE_HEIGHT = 40f
    const val INVESTIGATOR_SIGNATURE_X = 302.5f
    const val INVESTIGATOR_SIGNATURE_Y = 619f
    const val INVESTIGATOR_SIGNATURE_WIDTH = 245f
    const val INVESTIGATOR_SIGNATURE_HEIGHT = 40f

    val RESPONDENT_SIGNATURE_AREA = RectF(
        RESPONDENT_SIGNATURE_X,
        RESPONDENT_SIGNATURE_Y,
        RESPONDENT_SIGNATURE_X + RESPONDENT_SIGNATURE_WIDTH,
        RESPONDENT_SIGNATURE_Y + RESPONDENT_SIGNATURE_HEIGHT
    )
    val INVESTIGATOR_SIGNATURE_AREA = RectF(
        INVESTIGATOR_SIGNATURE_X,
        INVESTIGATOR_SIGNATURE_Y,
        INVESTIGATOR_SIGNATURE_X + INVESTIGATOR_SIGNATURE_WIDTH,
        INVESTIGATOR_SIGNATURE_Y + INVESTIGATOR_SIGNATURE_HEIGHT
    )
}
