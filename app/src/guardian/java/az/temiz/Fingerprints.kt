package az.temiz

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException

internal object Fingerprints {
    fun sha(input: InputStream, output: OutputStream?=null, stop: () -> Boolean = {false}): String {
        val digest=MessageDigest.getInstance("SHA-256")
        val buffer=ByteArray(64*1024)
        while(true) {
            if(stop()) throw CancellationException()
            val n=input.read(buffer)
            if(n<0) break
            digest.update(buffer,0,n)
            output?.write(buffer,0,n)
        }
        return digest.digest().joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') }
    }

    fun dHash(pixels: IntArray): Long {
        require(pixels.size==72)
        fun gray(p:Int) = ((p shr 16) and 255)*299 + ((p shr 8) and 255)*587 + (p and 255)*114
        var hash=0L
        for(y in 0..7) for(x in 0..7) {
            val i=y*9+x
            hash=(hash shl 1) or (if(gray(pixels[i])>gray(pixels[i+1])) 1L else 0L)
        }
        return hash
    }
    // At distance <= 4 at least one of five disjoint bands must match.
    fun bands(hash:Long) = List(5) { (hash ushr (it*13)) and 8191L }
    fun distance(a:Long,b:Long) = java.lang.Long.bitCount(a xor b)
}
