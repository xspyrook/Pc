#include <jni.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/ioctl.h>
#include <sys/utsname.h>
#include <sys/stat.h>
#include <cstring>
#include <string>

#ifndef KVMIO
#define KVMIO 0xAE
#endif
#ifndef KVM_GET_API_VERSION
#define KVM_GET_API_VERSION _IO(KVMIO, 0x00)
#endif

extern "C" {

JNIEXPORT jint JNICALL
Java_com_example_engine_NativeBridge_probeKvmApiVersion(JNIEnv* /*env*/, jobject /*thiz*/) {
    int fd = open("/dev/kvm", O_RDWR | O_CLOEXEC);
    if (fd < 0) {
        return -1;
    }
    int version = ioctl(fd, KVM_GET_API_VERSION, 0);
    close(fd);
    return static_cast<jint>(version);
}

JNIEXPORT jstring JNICALL
Java_com_example_engine_NativeBridge_getUnameSummary(JNIEnv* env, jobject /*thiz*/) {
    struct utsname uts {};
    if (uname(&uts) != 0) {
        return env->NewStringUTF("unknown");
    }
    std::string summary = std::string(uts.sysname) + " " + uts.release + " (" + uts.machine + ")";
    return env->NewStringUTF(summary.c_str());
}

JNIEXPORT jint JNICALL
Java_com_example_engine_NativeBridge_makeExecutable(JNIEnv* env, jobject /*thiz*/, jstring path) {
    const char* cPath = env->GetStringUTFChars(path, nullptr);
    if (!cPath) return -1;
    int res = chmod(cPath, 0755);
    env->ReleaseStringUTFChars(path, cPath);
    return static_cast<jint>(res);
}

} // extern "C"
