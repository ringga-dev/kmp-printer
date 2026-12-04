# Consumer ProGuard rules for kmp_printer-core
-keep public class ngga.ring.printer.KmpPrinter { *; }
-keep public interface ngga.ring.printer.manager.** { *; }
-keep class ngga.ring.printer.model.** { *; }
-keep class ngga.ring.printer.catalog.** { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn com.fazecast.jSerialComm.**
-dontwarn net.java.dev.jna.**
