package team.notefold.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import team.notefold.domain.*

object Imports {
    private val ocr by lazy { TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()) }
    private suspend fun read(ctx:Context,uri:Uri,limit:Int):ByteArray=withContext(Dispatchers.IO) {
        requireValid(uri.scheme=="content","请通过系统选择器导入文件")
        val input=ctx.contentResolver.openInputStream(uri) ?: throw Issue("文件不可读，请重新选择")
        input.use { stream ->
            val out=ByteArrayOutputStream()
            val buf=ByteArray(8192)
            while(true) {
                ensureActive()
                val n=stream.read(buf)
                if(n<0)break
                requireValid(out.size()+n<=limit,"文件太大，请选用 12 MiB 内的图片或 12,000 字内的文本")
                if(n>0)out.write(buf,0,n)
            }
            out.toByteArray()
        }
    }

    suspend fun text(ctx:Context,uri:Uri):String=withContext(Dispatchers.IO) {
        val b=read(ctx,uri,MAX_INPUT*4+4)
        val cs=if(b.size>=2 && ((b[0].toInt()==-2 && b[1].toInt()==-1)||
            (b[0].toInt()==-1 && b[1].toInt()==-2)))Charsets.UTF_16 else Charsets.UTF_8
        val t=runCatching { cs.newDecoder().decode(ByteBuffer.wrap(b)).toString() }.recoverCatching {
            Charset.forName("GB18030").newDecoder().decode(ByteBuffer.wrap(b)).toString()
        }.getOrElse { throw Issue("请使用 UTF-8、UTF-16 或 GB18030 纯文本文件") }.removePrefix("\uFEFF")
        requireValid(!t.contains('\u0000') && t.isNotBlank() && t.length<=MAX_INPUT,"请检查文件内容，支持 1 至 12,000 字的纯文本")
        t
    }

    suspend fun image(ctx:Context,uri:Uri):Bitmap=withContext(Dispatchers.IO) {
        val b=read(ctx,uri,12*1024*1024)
        val opt=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(b,0,b.size,opt)
        requireValid(opt.outWidth in 1..50000 && opt.outHeight in 1..50000,"图片格式或尺寸不支持")
        var power=1
        while(maxOf(opt.outWidth,opt.outHeight)/power>2600 ||
            (opt.outWidth.toLong()*opt.outHeight/power/power)>4_000_000L)power*=2
        val bitmap=BitmapFactory.decodeByteArray(b,0,b.size,BitmapFactory.Options().apply { inSampleSize=power })
            ?: throw Issue("图片无法解码，请换用 PNG 或 JPEG")
        val rotate=runCatching { b.inputStream().use { ExifInterface(it).rotationDegrees } }.getOrDefault(0)
        if(rotate==0)bitmap else Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,
            Matrix().apply { postRotate(rotate.toFloat()) },true)
    }

    suspend fun compare(bitmap:Bitmap):ReadingCheck=withContext(Dispatchers.Default) {
        val main=recognize(bitmap)
        ensureActive()
        val longest=maxOf(bitmap.width,bitmap.height)
        val scale=if(longest>=950)0.80 else 1.3
        val reduced=Bitmap.createScaledBitmap(bitmap,(bitmap.width*scale).toInt().coerceAtLeast(1),
            (bitmap.height*scale).toInt().coerceAtLeast(1),true)
        // Expose disagreements. A second view is not a confidence score.
        val second=try {recognize(reduced)} catch(_:Issue){""}
        ReadingCheck(main,second)
    }

    suspend fun recognize(bitmap:Bitmap):String=withContext(Dispatchers.Default) {
        val lines=ocr.process(InputImage.fromBitmap(bitmap,0)).await().textBlocks.flatMap { it.lines }
            .sortedWith(compareBy({ it.boundingBox?.top ?: 0 },{ it.boundingBox?.left ?: 0 }))
        val s=lines.joinToString("\n") { it.text }.trim()
            .replace(Regex("""(?<=[\u4E00-\u9FFF])\s*([：:])\s*"""),"：")
            .replace(Regex("""(?<=\d) *([:：]) *(?=\d)"""),":")
        requireValid(s.isNotBlank(),"未识别到文字，请换一张清晰的通知图")
        requireValid(s.length<=MAX_INPUT,"识别文字超长，请截取通知正文后再试")
        s
    }
}
