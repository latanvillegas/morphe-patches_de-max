package org.ungoogled.patches.samsungphotoeditor.misc

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val SERVICES = "Lorg/ungoogled/samsungphotoeditor/Services;"
private data class NativeBinding(val owner: String, val count: Int, val guard: String)
private val MEDIA_BINDINGS = listOf(
    NativeBinding("Lcom/samsung/android/sume/core/buffer/SharedBufferManager;", 4, "requireSumeMediaBuffer"),
    NativeBinding("Lcom/samsung/android/sume/core/plugin/SimgpPlugin;", 3, "requireSumeMediaBuffer"),
    NativeBinding("Lcom/samsung/android/sum/core/buffer/SharedBufferManager;", 4, "requireSumeMediaBuffer"),
    NativeBinding("Lcom/samsung/android/sum/core/plugin/SimgpPlugin;", 3, "requireSumCore"),
    NativeBinding("Lcom/samsung/vekit/External/NativeInterface;", 55, "requireVeFramework"),
)
private val INVOKES = setOf(
    Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE,
    Opcode.INVOKE_DIRECT, Opcode.INVOKE_DIRECT_RANGE,
    Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE,
    Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE,
    Opcode.INVOKE_SUPER, Opcode.INVOKE_SUPER_RANGE,
)
private fun MethodReference.signature() = "$definingClass->$name(${parameterTypes.joinToString("")})$returnType"

/**
 * 3.7.21.3: the HDR conversion wrappers ignore native status codes. A no-op would silently accept invalid
 * output buffers. Keep the JNI calls intact, and fail explicitly if their vendor library cannot be loaded.
 * Existing HDR exception handlers may then select the original bitmap or the SDR export path.
 * VEKit must also fail explicitly when its separate loader could not load the vendor library; never
 * fabricate export callbacks or a successful native framework. VexFwk availability and provenance logic are untouched.
 */
internal fun BytecodePatchContext.guardMissingMediaJni(): Set<String> {
    val guards = mutableMapOf<String, String>()
    val counts = MEDIA_BINDINGS.associate { binding ->
        val cls = mutableClassDefByOrNull(binding.owner)
            ?: throw PatchException("Missing media JNI class ${binding.owner}")
        val natives = cls.methods.filter { AccessFlags.NATIVE.isSet(it.accessFlags) }
        if (natives.size != binding.count) {
            throw PatchException("${binding.owner}: ${natives.size} native methods, expected ${binding.count}")
        }
        natives.forEach { guards[it.signature()] = binding.guard }
        binding.owner to 0
    }.toMutableMap()

    fun guardFor(instruction: Any): Pair<MethodReference, String>? {
        if (instruction !is ReferenceInstruction || instruction.opcode !in INVOKES) return null
        val reference = instruction.reference as? MethodReference ?: return null
        return guards[reference.signature()]?.let { reference to it }
    }

    val sites = mutableListOf<Pair<String, Method>>()
    classDefForEach { cls ->
        if (cls.type.startsWith("Lorg/ungoogled/")) return@classDefForEach
        cls.methods.forEach { method ->
            if (method.implementation?.instructions?.any { guardFor(it) != null } == true) {
                sites += cls.type to method
            }
        }
    }
    for ((owner, method) in sites) {
        val mutable = mutableClassDefBy(owner).methods.single {
            it.name == method.name && it.parameterTypes == method.parameterTypes && it.returnType == method.returnType
        }
        val instructions = mutable.implementation!!.instructions
        val indexes = instructions.indices.filter { guardFor(instructions[it]) != null }
        for (index in indexes.asReversed()) {
            val instruction = instructions[index]
            val (reference, guard) = guardFor(instruction) ?: throw PatchException("Media JNI call changed at $owner")
            val opcode = when (instruction.opcode) {
                Opcode.INVOKE_STATIC -> "invoke-static"
                Opcode.INVOKE_STATIC_RANGE -> "invoke-static/range"
                Opcode.INVOKE_DIRECT -> "invoke-direct"
                Opcode.INVOKE_DIRECT_RANGE -> "invoke-direct/range"
                Opcode.INVOKE_VIRTUAL -> "invoke-virtual"
                Opcode.INVOKE_VIRTUAL_RANGE -> "invoke-virtual/range"
                Opcode.INVOKE_INTERFACE -> "invoke-interface"
                Opcode.INVOKE_INTERFACE_RANGE -> "invoke-interface/range"
                Opcode.INVOKE_SUPER -> "invoke-super"
                Opcode.INVOKE_SUPER_RANGE -> "invoke-super/range"
                else -> throw PatchException("Unsupported JNI invoke ${instruction.opcode}")
            }
            val registers = when (instruction) {
                is FiveRegisterInstruction -> listOf(instruction.registerC, instruction.registerD,
                    instruction.registerE, instruction.registerF, instruction.registerG)
                    .take(instruction.registerCount).joinToString(", ") { "v$it" }
                is RegisterRangeInstruction -> if (instruction.registerCount == 0) "" else
                    "v${instruction.startRegister} .. v${instruction.startRegister + instruction.registerCount - 1}"
                else -> throw PatchException("Unsupported JNI invoke ${instruction.opcode}")
            }
            val original = "$opcode { $registers }, ${reference.signature()}"
            // Replace at the original labeled location: branch targets cannot skip the availability guard.
            mutable.replaceInstruction(index, "invoke-static {}, $SERVICES->$guard()V")
            mutable.addInstructions(index + 1, original)
            counts[reference.definingClass] = counts.getValue(reference.definingClass) + 1
        }
    }
    if (counts.values.any { it == 0 }) throw PatchException("Media JNI call coverage incomplete: $counts")
    java.util.logging.Logger.getLogger("SamsungPhotoEditor").info("Guarded media JNI calls: $counts")
    return counts.keys.toSet()
}
