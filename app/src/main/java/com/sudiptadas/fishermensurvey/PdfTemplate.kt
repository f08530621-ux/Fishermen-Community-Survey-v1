package com.sudiptadas.fishermensurvey

import android.graphics.RectF

/**
 * Geometry of the original two-page A4 questionnaire.
 * Coordinates are PDF points with a 595 x 842 page canvas.
 */
object PdfTemplate {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842

    // Page 2: place the handwritten marks in the two blank sign-off zones,
    // below their printed labels and above the original signature rules.
    val RESPONDENT_SIGNATURE_AREA = RectF(49.0f, 639.0f, 292.0f, 669.5f)
    val INVESTIGATOR_SIGNATURE_AREA = RectF(302.5f, 639.0f, 545.5f, 669.5f)
}
