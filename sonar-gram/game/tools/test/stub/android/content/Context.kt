package android.content
import java.io.File
/** JVM test stub: only what SaveManager needs. Real Android provides the rest. */
open class Context {
    open val filesDir: File = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
}
