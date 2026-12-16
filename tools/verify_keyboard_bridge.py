"""Optional Linux JNI smoke test after assembling the ARM64 debug build.

Requires JDK 17 (JAVA_HOME), Python 3 and GCC. This uses the compiled MoonBridge
and its original C text function with a recording sink in place of a live PC.
"""
from pathlib import Path
import os
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
temporary = tempfile.TemporaryDirectory()
work = Path(temporary.name)
classes = root / 'app/build/intermediates/javac/nonRoot_gameDebug/compileNonRoot_gameDebugJavaWithJavac/classes'
jdk = Path(os.environ["JAVA_HOME"]).resolve()
src=(root/'app/src/main/jni/moonlight-core/simplejni.c').read_text()
start=src.index('JNIEXPORT void JNICALL\nJava_com_limelight_nvstream_jni_MoonBridge_sendUtf8Bytes(')
func=src[start:src.index('\n}',start)+2]
(work/'captured.c').write_text('''#include <jni.h>
#include <stdio.h>
JNIEXPORT void JNICALL Java_com_limelight_nvstream_jni_MoonBridge_init(JNIEnv* env, jclass type) {}
static int LiSendUtf8TextEvent(const char* text, unsigned int n) {
   return fwrite(text,1,n,stdout)==n?0:-1;
}
'''+func+'\n')
(work/'Check.java').write_text('''import com.limelight.nvstream.jni.MoonBridge;
public final class Check {
    public static void main(String[] args) {
        MoonBridge.sendUtf8Text(null);
        MoonBridge.sendUtf8Text("");
        MoonBridge.sendUtf8Text("a".repeat(511) + "🏹日é" + (char)0 + "after");
        MoonBridge.sendUtf8Text("!🎮");
    }
}''')
subprocess.run(['gcc','-shared','-fPIC','-I'+str(jdk/'include'),'-I'+str(jdk/'include/linux'),'captured.c','-o','libmoonlight-core.so'],cwd=work,check=True)
subprocess.run([jdk/'bin/javac','-encoding','UTF-8','-cp',classes,'Check.java'],cwd=work,check=True)
blob=subprocess.check_output([jdk/'bin/java','-Xcheck:jni','-Djava.library.path=.','-cp','.:{}'.format(classes),'Check'],cwd=work)
expect=('a'*511+'🏹日é\0after!🎮').encode()
assert blob==expect,(len(blob),blob[-32:])
print("Host JVM / JNI capture passed for the compiled MoonBridge and native UTF-8 function.",len(blob),"bytes identical.")

temporary.cleanup()
