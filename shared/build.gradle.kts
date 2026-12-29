// What Onemony decides, as Kotlin Multiplatform: devices, settings, what HarmonyOS is told about itself and the network, logs, the terminal. Nothing here knows Android.
plugins { kotlin("multiplatform") }
kotlin {
    jvm { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    sourceSets { commonTest.dependencies { implementation(kotlin("test")) } }
}
// tools/try.sh: the code that makes a HarmonyOS out of an update package, on the computer
tasks.register<JavaExec>("tryFirmware") { val main = kotlin.jvm().compilations.getByName("main"); dependsOn(main.compileTaskProvider); classpath(main.output.allOutputs, main.runtimeDependencyFiles); mainClass.set("onemony.TryKt"); maxHeapSize = "1g" }
