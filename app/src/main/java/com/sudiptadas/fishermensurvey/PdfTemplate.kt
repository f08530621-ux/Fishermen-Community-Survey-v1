package com.sudiptadas.fishermensurvey

/**
 * Page geometry and signature anchors for the two-page monochrome questionnaire.
 * Update these anchors together with PdfGenerator when a revised paper schedule is supplied.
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
}
