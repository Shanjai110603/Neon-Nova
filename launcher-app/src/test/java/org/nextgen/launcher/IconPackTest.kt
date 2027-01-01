package org.nextgen.launcher

import android.util.Xml
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.nextgen.launcher.features.icons.IconPack
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestLauncherApplication::class)
class IconPackTest {
    @Test
    fun indexMapsActivitiesAndSkipsOtherEntries() {
        val xml = """<resources>
            <iconback img1="back"/>
            <item component="ComponentInfo{com.a/com.a.Main}" drawable="a"/>
            <item component="ComponentInfo{com.b/.Main}" drawable="b"/>
            <item component="ComponentInfo{com.a/com.a.Main}" drawable="later"/>
            <item component=":CALENDAR" drawable="c"/>
            <item component="ComponentInfo{com.d/com.d.Main}"/>
        </resources>"""
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        assertEquals(mapOf("com.a/com.a.Main" to "a", "com.b/com.b.Main" to "b"), IconPack.parseIndex(parser))
    }
}
