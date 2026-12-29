package app.onemony

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import java.io.File

/**
 * Who answers for Android's framework while HarmonyOS has the phone. The camera's and the sound's services (cameraserver, audioserver) are programs of their own and live on without the framework, but before they
 * open a camera or a microphone they ask it: may this user do that, is the camera switched off, who is in front? Without an answer they wait for ever or refuse. takeover.sh starts this program as root; it takes the
 * empty places at Android's service manager and says yes to the system's own users (Host.kt is root) and no to every other one, HarmonyOS' programs among them. It decides nothing else and keeps nothing.
 * takeover.sh ends it before the framework comes back: what a dead program has registered, Android forgets by itself.
 * The numbers of the calls are read from the Android it runs on, not written down here: they change from version to version. The questions were read in AOSP 16 and 17 (frameworks/av, services/camera and media/utils).
 */
object Standin {
    /** Below 10000 are Android's own users. */
    private fun ours(uid: Int) = uid >= 0 && uid % 100000 < 10000
    private const val YES = 0; private const val NO = -1; private const val TOP = 2 // PackageManager.PERMISSION_*, ActivityManager.PROCESS_STATE_TOP
    private const val REFUSED = 2 // PermissionChecker.PERMISSION_HARD_DENIED
    private const val FIFO = 1 or 0x40000000 // SCHED_FIFO | SCHED_RESET_ON_FORK

    /** One call: its name, what came with it, and where the answer goes. True: answered; otherwise zeros go back, which are "no", "none" and "allowed" in all of these. */
    private class Place(val name: String, val type: String, val answer: (String, Parcel, Parcel) -> Boolean = { _, _, _ -> false })

    private fun source(d: Parcel): Int { val c = Class.forName("android.content.AttributionSourceState"); val o = d.readTypedObject(c.getField("CREATOR").get(null) as android.os.Parcelable.Creator<*>) ?: return -1; return c.getField("uid").getInt(o) }
    private fun Parcel.ok() = apply { writeNoException() }

    private val places = listOf(
        Place("permission", "android.os.IPermissionController") { n, d, r -> when (n) {
            "checkPermission" -> { d.readString(); d.readInt(); r.ok().writeInt(if (ours(d.readInt())) 1 else 0); true }
            "getPackagesForUid" -> { r.ok().writeStringArray(arrayOf("android")); true } // for a name in a log, and the sound's service takes nobody without one
            else -> false } },
        Place("permission_checker", "android.permission.IPermissionChecker") { n, d, r -> when (n) {
            "checkPermission" -> { d.readString(); r.ok().writeInt(if (ours(source(d))) YES else REFUSED); true }
            "checkOp" -> { d.readInt(); r.ok().writeInt(if (ours(source(d))) YES else REFUSED); true }
            else -> false } },
        Place("appops", "com.android.internal.app.IAppOpsService") { n, _, r -> if (n == "permissionToOpCode") { r.ok().writeInt(-1); true } else false },
        Place("activity", "android.app.IActivityManager") { n, d, r -> when (n) {
            "isUidActive" -> { r.ok().writeInt(1); true }
            "getUidProcessState" -> { r.ok().writeInt(TOP); true }
            "checkPermission" -> { d.readString(); d.readInt(); r.ok().writeInt(if (ours(d.readInt())) YES else NO); true }
            "registerUidObserverForUids" -> { r.ok().writeStrongBinder(Binder()); true }
            else -> false } },
        // whose camera it is, when two want one: the lowest score wins
        Place("processinfo", "android.os.IProcessInfoService") { n, d, r -> if (!n.startsWith("getProcessStates")) false else { val k = d.createIntArray()?.size ?: 0; r.ok().writeIntArray(IntArray(k) { TOP }); if ("Scores" in n) r.writeIntArray(IntArray(k)); true } },
        Place("media.camera.proxy", "android.hardware.ICameraServiceProxy"),
        Place("sensor_privacy", "android.hardware.ISensorPrivacyManager"),
        // the threads that carry sound and pictures want to be on time
        Place("scheduling_policy", "android.os.ISchedulingPolicyService") { n, d, r -> if (n != "requestPriority" || !ours(Binder.getCallingUid())) false else { d.readInt(); val tid = d.readInt(); val prio = d.readInt()
            try { if (prio in 1..3) Process::class.java.getMethod("setThreadScheduler", Int::class.java, Int::class.java, Int::class.java).invoke(null, tid, FIFO, prio) } catch (e: ReflectiveOperationException) { said("no place in time for $tid: ${e.cause ?: e}") }
            r.ok().writeInt(YES); true } },
        // one name for each user, if an empty one: media.metrics takes the first without looking whether there is any, and crashes
        Place("package_native", "android.content.pm.IPackageManagerNative") { n, d, r -> if (n != "getNamesForUids") false else { r.ok().writeStringArray(Array(d.createIntArray()?.size ?: 0) { "" }); true } },
        // only when Sensors, below, cannot give the real one: a camera's driver waits for it without end, so it gets an error at once
        Place("android.frameworks.sensorservice.ISensorManager/default", "android.frameworks.sensorservice.ISensorManager") { _, _, r -> val c = Class.forName("android.os.ServiceSpecificException"); r.writeException(c.getConstructor(Int::class.java, String::class.java).newInstance(1, "no sensors") as Exception); true },
    )

    private val told = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private fun said(t: String) { if (told.putIfAbsent(t, true) == null) { println("${java.time.LocalTime.now().withNano(0)} $t"); System.out.flush() } }

    /** What the calls of an interface are called in this Android. */
    private fun calls(type: String): Map<Int, String> { val c = try { Class.forName("$type\$Stub") } catch (e: ClassNotFoundException) { return emptyMap() }
        return c.declaredFields.filter { it.name.startsWith("TRANSACTION_") && it.type == Int::class.javaPrimitiveType }.associate { it.isAccessible = true; it.getInt(null) to it.name.removePrefix("TRANSACTION_") } }

    private class Desk(val p: Place) : Binder() { private val names = calls(p.type); val late = '/' in p.name
        init { attachInterface(null, p.type); if (late) Binder::class.java.getMethod("markVintfStability").invoke(this) }
        val known get() = names.isNotEmpty() || late
        override fun onTransact(code: Int, d: Parcel, r: Parcel?, flags: Int): Boolean {
            if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) return super.onTransact(code, d, r, flags)
            val n = names[code] ?: "call $code"; val o = r ?: Parcel.obtain(); d.enforceInterface(p.type); said("${p.name}: $n, for user ${getCallingUid()}")
            try { val at = o.dataPosition(); if (p.answer(n, d, o)) return true; o.setDataSize(at); o.setDataPosition(at) } catch (e: Exception) { said("${p.name}: $n: $e"); o.setDataSize(0); o.setDataPosition(0) } finally { if (r == null) o.recycle() }
            if (r != null) { r.writeNoException(); for (i in 0 until 16) r.writeInt(0) }; return true } }

    /** FOLDER: takeover.sh's own. `services` there is the list of what Android had; it ends with this program, not by itself. */
    @JvmStatic fun main(a: Array<String>) { try { if (Process.myUid() != 0) throw SecurityException("this is for takeover.sh, as root"); val dir = File(a[0]); val m = Class.forName("android.os.ServiceManager"); val look = m.getMethod("checkService", String::class.java); val add = m.getMethod("addService", String::class.java, IBinder::class.java)
            val had = File(dir, "services").let { if (it.isFile) it.readText() else "" }; val open = places.filter { had.isEmpty() || Regex("\\b${Regex.escape(it.name)}: \\[").containsMatchIn(had) }.map { Desk(it) }.toMutableList(); val none = open.filter { !it.known }; for (d in none) said("this Android has no ${d.p.type}"); open -= none.toSet()
            var ready = false; while (true) { if (File(dir, "stopped").exists()) { val i = open.iterator(); while (i.hasNext()) { val d = i.next(); if (d.late && !File(dir, "nosense").exists()) continue; if (look.invoke(null, d.p.name) != null) continue; try { add.invoke(null, d.p.name, d); said("${d.p.name} is taken") } catch (e: ReflectiveOperationException) { said("${d.p.name} is not to be had: ${e.cause ?: e}") }; i.remove() }
                if (open.all { it.late } && !ready) { ready = true; File(dir, "standing").writeText("1") } }
                Thread.sleep(if (open.isEmpty()) 60000 else if (ready) 500 else 50) }
        } catch (e: Throwable) { println(e.stackTraceToString()); System.out.flush(); Runtime.getRuntime().halt(1) } }
}

/**
 * The phone's sensors without Android's framework. Their service lives inside of it (system_server), and camera drivers wait for it before they open: the turning sensor steadies the picture. So the service's own code
 * is started here, from this Android's files, as SystemServer.java does it (AOSP 13 to 17: com.android.server.sensors.SensorService, SystemServer.startISensorManagerService). A program of its own, because that
 * code ends its process when something is not to its liking; takeover.sh then goes on without it.
 */
object Sensors {
    private fun path(): String = System.getenv("SYSTEMSERVERCLASSPATH") ?: File("/data/system/environ/classpath").readLines().first { it.startsWith("export SYSTEMSERVERCLASSPATH ") }.substringAfterLast(' ')
    private fun any(c: Class<*>) = java.lang.reflect.Proxy.newProxyInstance(c.classLoader, arrayOf(c)) { _, m, _ -> when (m.returnType) { Boolean::class.javaPrimitiveType -> false; Int::class.javaPrimitiveType -> 0; else -> null } }
    @JvmStatic fun main(a: Array<String>) { try { if (Process.myUid() != 0) throw SecurityException("this is for takeover.sh, as root"); val dir = File(a[0])
            // the framework's classes with the framework's right to its own libraries, which no other way of loading gives
            val sdk = android.os.Build.VERSION.SDK_INT; val l = Class.forName("com.android.internal.os.ZygoteInit").declaredMethods.first { it.name == "createPathClassLoader" }.apply { isAccessible = true }.let { m -> m.invoke(null, *m.parameterTypes.map<Class<*>, Any> { if (it == String::class.java) path() else sdk }.toTypedArray()) } as ClassLoader; Thread.currentThread().contextClassLoader = l
            val server = Class.forName("com.android.server.SystemServer", false, l); Runtime::class.java.getDeclaredMethod("loadLibrary0", ClassLoader::class.java, Class::class.java, String::class.java).apply { isAccessible = true }.invoke(Runtime.getRuntime(), l, server, "android_servers"); println("the framework's library is there")
            while (!File(dir, "stopped").exists() || Class.forName("android.os.ServiceManager").getMethod("checkService", String::class.java).invoke(null, "permission") == null) Thread.sleep(50)
            val own = Class.forName("com.android.server.sensors.SensorService", false, l).declaredMethods.first { it.name == "startSensorServiceNative" }.apply { isAccessible = true }; own.invoke(null, *own.parameterTypes.map { any(it) }.toTypedArray()); println("sensorservice stands")
            server.getDeclaredMethod("startISensorManagerService").apply { isAccessible = true }.invoke(null); println("the drivers' way to it stands"); System.out.flush(); File(dir, "sensing").writeText("1"); while (true) Thread.sleep(60000)
        } catch (e: Throwable) { println(e.stackTraceToString()); System.out.flush(); Runtime.getRuntime().halt(1) } }
}
