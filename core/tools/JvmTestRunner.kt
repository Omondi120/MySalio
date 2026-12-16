// A minimal test runner for tools/test-jvm.ps1: runs every @Test method of the given classes and reports, without
// JUnitCore (which needs the Hamcrest library that Android Studio doesn't ship). Gradle builds use the normal runner.
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    var passed = 0
    val failures = mutableListOf<String>()
    for (name in args) {
        val cls = Class.forName(name)
        val tests = cls.methods.filter { m -> m.annotations.any { it.annotationClass.qualifiedName == "org.junit.Test" } }.sortedBy { it.name }
        for (m in tests) {
            val instance = cls.getDeclaredConstructor().newInstance()
            try {
                m.invoke(instance)
                passed++
                println("  PASS ${cls.simpleName}.${m.name}")
            } catch (e: java.lang.reflect.InvocationTargetException) {
                val cause = e.targetException
                failures += "${cls.simpleName}.${m.name}: ${cause.message ?: cause}"
                println("  FAIL ${cls.simpleName}.${m.name}\n       ${cause.message ?: cause}")
            }
        }
    }
    println("${passed} passed, ${failures.size} failed")
    exitProcess(if (failures.isEmpty() && passed > 0) 0 else 1)
}
