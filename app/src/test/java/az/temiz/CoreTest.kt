package az.temiz

import org.junit.Assert.*
import org.junit.Test
import java.io.InputStream
import java.util.concurrent.CancellationException

class CoreTest {
    @Test fun emptyAndLarge() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Fingerprints.sha(byteArrayOf().inputStream()))
        val tags=FileRules.tags("primary:Download/file.apk",1L shl 40,1,91L*FileRules.DAY)
        assertEquals(",large,old,apk,",tags)
        assertEquals(",empty,",FileRules.tags("primary:Download/sub",0,null,1,true))
        assertEquals(",chat,",FileRules.tags("primary:Android/media/com.whatsapp/WhatsApp/a.jpg",5,null,1))
        assertEquals(",temp,",FileRules.tags("primary:Download/a.tmp",1,null,1))
    }
    @Test fun boundedReads() {
        var left=64*1024*1024
        val stream=object:InputStream(){
            override fun read():Int=error("Unexpected single byte read")
            override fun read(b:ByteArray,off:Int,len:Int):Int {
                assertTrue(len<=65536)
                if(left==0)return -1
                left-=len
                return len
            }
        }
        assertEquals(64,Fingerprints.sha(stream).length)
        assertEquals(0,left)
    }
    @Test(expected=CancellationException::class) fun cancelled() {
        Fingerprints.sha(byteArrayOf(1).inputStream(),null){true}
    }
    @Test fun identicalAndSimilar() {
        fun digest(t:String)=Fingerprints.sha(t.byteInputStream())
        assertEquals(digest("abc"),digest("abc"))
        assertNotEquals(digest("abc"),digest("abd"))
        val a=Fingerprints.dHash(IntArray(72){it})
        val b=Fingerprints.dHash(IntArray(72){it+1})
        assertEquals(0,Fingerprints.distance(a,b))
        assertTrue(Fingerprints.bands(0L).zip(Fingerprints.bands(15L)).any { it.first==it.second })
        assertEquals(64,Fingerprints.distance(0L,-1L))
    }
    @Test fun protectedBoundary() {
        assertTrue(Protection.system("primary:Android/data/app/cache"))
        assertTrue(Protection.system("primary:files/private.jks"))
        assertTrue(Protection.covered("primary:DCIM/a","primary:dcim",true))
        assertFalse(Protection.covered("primary:DCIM2/a","primary:dcim",true))
        assertFalse(Protection.covered("primary:a/b","primary:a",false))
    }
    @Test fun thresholdsAndUnknowns() {
        assertTrue(Rules.evaluate(null,null,null,emptyList(),0,0,null).isEmpty())
        assertEquals(setOf("ram","disk","heat","growth","old","copies"),
            Rules.evaluate(1L,10L,42.0,listOf(true,true,true),1L,4L,1073741824L).map { it.code }.toSet())
        assertTrue(Rules.evaluate(11,100,41.99,listOf(true,false,true),0,0,1024).isEmpty())
    }
}
