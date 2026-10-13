package com.federis.edge.sample

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Original app-drawn templates; no remote image assets or image-generation API. */
object MemeRenderer {
    fun render(captions: MemeCaptions, template: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(960, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (template == 0) Color.rgb(28, 43, 65) else Color.rgb(53, 30, 74))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = if (template == 0) Color.rgb(255, 199, 87) else Color.rgb(133, 226, 208)
        canvas.drawCircle(480f, 480f, 205f, paint)
        paint.color = Color.rgb(28, 43, 65)
        if (template == 0) {
            canvas.drawCircle(410f, 435f, 20f, paint); canvas.drawCircle(550f, 435f, 20f, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 15f
            canvas.drawArc(375f, 440f, 585f, 585f, 10f, 160f, false, paint)
        } else {
            canvas.drawRoundRect(370f, 400f, 450f, 450f, 15f, 15f, paint)
            canvas.drawRoundRect(510f, 400f, 590f, 450f, 15f, 15f, paint)
            canvas.drawRect(450f, 414f, 510f, 427f, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 14f
            canvas.drawArc(400f, 475f, 560f, 575f, 10f, 150f, false, paint)
        }
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 52f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        fun caption(value: String, top: Int) {
            text.textSize = 52f
            fun layout() = StaticLayout.Builder.obtain(value, 0, value.length, text, 864)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build()
            var layout = layout()
            while (layout.height > 220 && text.textSize > 24f) { text.textSize -= 2f; layout = layout() }
            canvas.save(); canvas.translate(48f, top + (220 - layout.height) / 2f); layout.draw(canvas); canvas.restore()
        }
        caption(captions.top, 25); caption(captions.bottom, 715)
        return bitmap
    }
}
