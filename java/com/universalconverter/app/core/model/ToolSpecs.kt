package com.universalconverter.app.core.model

import android.net.Uri
import com.universalconverter.app.core.io.Feed
import com.universalconverter.app.core.io.Workspace

/**
 * Look and input rules of a tool.
 * [pdfFeed] / [imageFeed] say which picker inside the tool receives a chosen PDF / photo.
 * A tool with neither works without any document (calculators, QR, ZIP...).
 */
class ToolSpec(
    val icon: String,
    val color: Long,
    val pdfFeed: Feed? = null,
    val imageFeed: Feed? = null,
    val optionalInput: Boolean = false
) {
    val needsDocument: Boolean get() = pdfFeed != null || imageFeed != null
}

class Plan(val feed: Feed, val uris: List<Uri>)

object ToolSpecs {

    private val DOC = Feed.DOC
    private val CONTENT = Feed.CONTENT
    private val MULTI = Feed.MULTI

    private val FALLBACK = ToolSpec("🧰", 0xFF607D8B)

    fun of(id: ToolId): ToolSpec = SPECS[id] ?: FALLBACK

    /** What to hand to the tool for this document, or null when the tool cannot use it. */
    fun planFor(spec: ToolSpec, ws: Workspace): Plan? {
        if (ws.hasPdf && spec.pdfFeed != null) return Plan(spec.pdfFeed, ws.pdfs)
        if (ws.hasImages && spec.imageFeed != null) return Plan(spec.imageFeed, ws.images)
        return null
    }

    private val SPECS: Map<ToolId, ToolSpec> = mapOf(
        // ---- PDF tools (reds / oranges)
        ToolId.MERGE_PDF to ToolSpec("🔗", 0xFFE53935, pdfFeed = MULTI),
        ToolId.SPLIT_PDF to ToolSpec("✂️", 0xFFF4511E, pdfFeed = DOC),
        ToolId.EDIT_PDF to ToolSpec("✏️", 0xFFD81B60, pdfFeed = DOC),
        ToolId.TRANSLATE_PDF to ToolSpec("🌐", 0xFF8E24AA, pdfFeed = DOC),
        ToolId.OCR_PDF to ToolSpec("🔍", 0xFF5E35B1, pdfFeed = DOC),
        ToolId.PDF_INSIGHT to ToolSpec("💡", 0xFFFB8C00, pdfFeed = DOC),
        ToolId.ORGANIZE_PDF to ToolSpec("🗂️", 0xFFEF6C00, pdfFeed = DOC),
        ToolId.ROTATE_PDF to ToolSpec("🔄", 0xFFFF7043, pdfFeed = DOC),
        ToolId.PAGE_NUMBERS to ToolSpec("🔢", 0xFFC62828, pdfFeed = DOC),
        ToolId.WATERMARK to ToolSpec("💧", 0xFF0288D1, pdfFeed = DOC, imageFeed = DOC),
        ToolId.CROP_PDF to ToolSpec("📐", 0xFFAD1457, pdfFeed = DOC),
        ToolId.PROTECT_PDF to ToolSpec("🔒", 0xFF37474F, pdfFeed = DOC),
        ToolId.SIGN_PDF to ToolSpec("✍️", 0xFF283593, pdfFeed = DOC),
        ToolId.COMPARE_PDF to ToolSpec("⚖️", 0xFF6D4C41, pdfFeed = DOC),
        ToolId.REPAIR_PDF to ToolSpec("🛠️", 0xFF455A64, pdfFeed = DOC),
        ToolId.COMPRESS_PDF to ToolSpec("🗜️", 0xFF00897B, pdfFeed = DOC),
        ToolId.PDF_TO_IMAGE to ToolSpec("📄", 0xFF3949AB, pdfFeed = DOC),
        ToolId.PDF_WORD to ToolSpec("📝", 0xFF1565C0, pdfFeed = DOC),
        ToolId.IMAGES_TO_PDF to ToolSpec("🖼️", 0xFFD32F2F, imageFeed = MULTI),
        ToolId.A4_SHEET to ToolSpec("🆔", 0xFF00838F, pdfFeed = DOC, imageFeed = DOC),
        ToolId.SCAN_TO_PDF to ToolSpec("📷", 0xFF2E7D32),

        // ---- text from handwriting / photos
        ToolId.HANDWRITTEN_TO_PDF to ToolSpec("🖋️", 0xFF6A1B9A, pdfFeed = DOC, imageFeed = DOC),
        ToolId.INK_WRITE to ToolSpec("👆", 0xFF7B1FA2),
        ToolId.TABLE_EXCEL to ToolSpec("📊", 0xFF2E7D32, imageFeed = CONTENT),
        ToolId.TRANSLATE to ToolSpec("🈯", 0xFF1976D2, pdfFeed = DOC, imageFeed = CONTENT, optionalInput = true),

        // ---- image tools (purples / blues)
        ToolId.IMAGE_RESIZE to ToolSpec("📏", 0xFF5C6BC0, imageFeed = CONTENT),
        ToolId.BG_ERASE to ToolSpec("🧹", 0xFF7E57C2, imageFeed = CONTENT),
        ToolId.SIGNATURE to ToolSpec("🖊️", 0xFF3F51B5, imageFeed = CONTENT),
        ToolId.FORMAT_CONVERT to ToolSpec("🔁", 0xFF039BE5, imageFeed = MULTI),
        ToolId.ID_PHOTO to ToolSpec("👤", 0xFF1E88E5, imageFeed = CONTENT),
        ToolId.UPSCALE to ToolSpec("🔭", 0xFF8E24AA, imageFeed = CONTENT),
        ToolId.BLUR_FACE to ToolSpec("😶", 0xFF546E7A, imageFeed = CONTENT),
        ToolId.IMAGE_EDIT to ToolSpec("🎨", 0xFFEC407A, imageFeed = CONTENT),
        ToolId.MASK_ID to ToolSpec("🛡️", 0xFF00695C, imageFeed = CONTENT),
        ToolId.ENHANCE to ToolSpec("✨", 0xFFFFB300, imageFeed = CONTENT),

        // ---- everyday tools (teals)
        ToolId.QR_CODE to ToolSpec("🔳", 0xFF212121),
        ToolId.VOICE_TYPE to ToolSpec("🎤", 0xFFE64A19),
        ToolId.AGE_CALC to ToolSpec("🎂", 0xFFF06292),
        ToolId.CALCULATOR to ToolSpec("🧮", 0xFF00897B),
        ToolId.UNIT_CONVERT to ToolSpec("🌡️", 0xFF26A69A),
        ToolId.NUMBER_WORDS to ToolSpec("🔤", 0xFF00ACC1),
        ToolId.TEXT_TOOLS to ToolSpec("🔡", 0xFF43A047),

        // ---- file tools (greens)
        ToolId.ZIP_TOOLS to ToolSpec("🗃️", 0xFF558B2F),
        ToolId.DUPLICATE_FINDER to ToolSpec("👯", 0xFF7CB342)
    )
}
