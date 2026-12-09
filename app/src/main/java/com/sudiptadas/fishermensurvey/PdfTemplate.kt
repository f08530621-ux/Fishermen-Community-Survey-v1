package com.sudiptadas.fishermensurvey

import android.graphics.RectF

/**
 * Shared source-template geometry.
 *
 * The original PDF uses a 595.44 x 841.68 point page. Android PdfDocument
 * accepts integer page dimensions, so the overlay is emitted on 595 x 842;
 * field anchors themselves use measured source-PDF point coordinates.
 */
object PdfTemplate {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val PAGE_WIDTH_POINTS = 595.44f
    const val PAGE_HEIGHT_POINTS = 841.68f

    // Kept for callers that need the overall signature panel bounds.
    const val SIGNATURE_BOX_TOP = 626.47f
    const val SIGNATURE_BOX_BOTTOM = 674.59f
    const val RESPONDENT_SIGNATURE_X = 52f
    const val RESPONDENT_SIGNATURE_Y = 638f
    const val RESPONDENT_SIGNATURE_WIDTH = 238f
    const val RESPONDENT_SIGNATURE_HEIGHT = 24f
    const val INVESTIGATOR_SIGNATURE_X = 304f
    const val INVESTIGATOR_SIGNATURE_Y = 638f
    const val INVESTIGATOR_SIGNATURE_WIDTH = 134f
    const val INVESTIGATOR_SIGNATURE_HEIGHT = 24f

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
