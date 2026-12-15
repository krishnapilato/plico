package com.khovakrishnapilato.pixelpaper.media

import android.graphics.Bitmap
import com.khovakrishnapilato.pixelpaper.data.files.ImageSize
import java.io.File
import java.io.IOException
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers.ClassParameter

/**
 * A computer has no GPU to lend: on Windows a photograph meant for it is refused, on Linux the whole process dies.
 * So it is refused everywhere, as by a phone that can not draw. RenderingTest looks at what is drawn, on a phone.
 */
@Implements(className = "com.khovakrishnapilato.pixelpaper.media.DecodeKt", isInAndroidSdk = false)
object NoGpu {
    @JvmStatic
    @Implementation
    fun decode(file: File, software: Boolean, scale: Function1<ImageSize, Double>): Bitmap {
        if (!software) throw IOException("No GPU on a computer")
        return Shadow.directlyOn(
            Class.forName("com.khovakrishnapilato.pixelpaper.media.DecodeKt"),
            "decode",
            ClassParameter.from(File::class.java, file),
            ClassParameter.from(Boolean::class.javaPrimitiveType, software),
            ClassParameter.from(Function1::class.java, scale),
        )
    }
}
