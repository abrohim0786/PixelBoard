/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.patches.gboard.features.keyboard

import com.akshaykadam.pixelboard.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import com.akshaykadam.pixelboard.patches.gboard.shared.invokeRegisters
import com.akshaykadam.pixelboard.patches.gboard.shared.isMethodReference
import com.akshaykadam.pixelboard.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import com.akshaykadam.pixelboard.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import com.akshaykadam.pixelboard.patches.gboard.shared.runtimeabi.RuntimeCallId
import com.akshaykadam.pixelboard.patches.shared.BytecodePatchContext
import com.akshaykadam.pixelboard.patches.shared.Constants.COMPATIBILITY_GBOARD
import com.akshaykadam.pixelboard.patches.shared.MutableMethod
import com.akshaykadam.pixelboard.patches.shared.addInstructions
import com.akshaykadam.pixelboard.patches.shared.bytecodePatch
import com.akshaykadam.pixelboard.patches.shared.replaceInstruction
import java.lang.reflect.Modifier

private const val INPUT_METHOD_SERVICE_TYPE =
    "Landroid/inputmethodservice/InputMethodService;"
private const val EDITOR_INFO_TYPE =
    "Landroid/view/inputmethod/EditorInfo;"
private const val INPUT_CONNECTION_COMMIT_TEXT_TARGET =
    "Landroid/view/inputmethod/InputConnection;->commitText(Ljava/lang/CharSequence;I)Z"
private const val INPUT_CONNECTION_SET_COMPOSING_TEXT_TARGET =
    "Landroid/view/inputmethod/InputConnection;->setComposingText(Ljava/lang/CharSequence;I)Z"

private val SKIPPED_SCAN_PREFIXES = listOf(
    "Lcom/akshaykadam/pixelboard/",
    "Landroid/",
    "Landroidx/",
    "Ljava/",
    "Ljavax/",
    "Lkotlin/",
    "Lkotlinx/",
    "Lcom/google/android/material/",
)

internal val gboardPixelBoardInputPatch = bytecodePatch(
    description = "Hook Gboard IME input lifecycle, InputConnection.commitText, and InputConnection.setComposingText for Stylish Unicode Fonts, live word tracking, safety bypasses, and live gesture execution.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        val superclassByType = HashMap<String, String?>()
        val commitTextOwnerTypes = LinkedHashSet<String>()
        val setComposingTextOwnerTypes = LinkedHashSet<String>()
        val commitTextRuntimeRef = RuntimeAbiCatalog.abi(RuntimeCallId.GESTURES_RUNTIME_COMMIT_TEXT).reference
        val setComposingTextRuntimeRef = RuntimeAbiCatalog.abi(RuntimeCallId.GESTURES_RUNTIME_SET_COMPOSING_TEXT).reference

        mutableClassDefByOrNull { classDef ->
            val type = classDef.type
            superclassByType[type] = classDef.superclass
            if (shouldScanClass(type)) {
                var hasCommitTextCall = false
                var hasSetComposingTextCall = false
                for (method in classDef.methods) {
                    val instructions = method.implementation?.instructions ?: continue
                    for (inst in instructions) {
                        if (!hasCommitTextCall &&
                            !inst.isMethodReference(commitTextRuntimeRef) &&
                            inst.invokeRegisters(INPUT_CONNECTION_COMMIT_TEXT_TARGET) != null
                        ) {
                            hasCommitTextCall = true
                        }
                        if (!hasSetComposingTextCall &&
                            !inst.isMethodReference(setComposingTextRuntimeRef) &&
                            inst.invokeRegisters(INPUT_CONNECTION_SET_COMPOSING_TEXT_TARGET) != null
                        ) {
                            hasSetComposingTextCall = true
                        }
                        if (hasCommitTextCall && hasSetComposingTextCall) {
                            break
                        }
                    }
                    if (hasCommitTextCall && hasSetComposingTextCall) {
                        break
                    }
                }
                if (hasCommitTextCall) {
                    commitTextOwnerTypes.add(type)
                }
                if (hasSetComposingTextCall) {
                    setComposingTextOwnerTypes.add(type)
                }
            }
            false
        }

        hookInputMethodServices(superclassByType)
        hookInputConnectionCommitText(commitTextOwnerTypes, commitTextRuntimeRef)
        hookInputConnectionSetComposingText(setComposingTextOwnerTypes, setComposingTextRuntimeRef)
    }
}

private fun shouldScanClass(type: String): Boolean {
    for (prefix in SKIPPED_SCAN_PREFIXES) {
        if (type.startsWith(prefix)) {
            return false
        }
    }
    return true
}

private fun isInputMethodServiceSubclass(
    type: String,
    superclassByType: Map<String, String?>,
): Boolean {
    if (!shouldScanClass(type)) {
        return false
    }
    var current: String? = superclassByType[type]
    var depth = 0
    while (current != null && depth < 12) {
        if (current == INPUT_METHOD_SERVICE_TYPE) {
            return true
        }
        current = superclassByType[current]
        depth++
    }
    return false
}

private fun BytecodePatchContext.hookInputMethodServices(
    superclassByType: Map<String, String?>,
) {
    val startInputCall = RuntimeCallId.GESTURES_RUNTIME_ON_START_INPUT_VIEW
    val startInputAbiRef = RuntimeAbiCatalog.abi(startInputCall).reference
    val finishInputCall = RuntimeCallId.GESTURES_RUNTIME_ON_FINISH_INPUT
    val finishInputAbiRef = RuntimeAbiCatalog.abi(finishInputCall).reference

    for (type in superclassByType.keys) {
        if (!isInputMethodServiceSubclass(type, superclassByType)) {
            continue
        }
        val imeClass = mutableClassDefByOrNull(type) ?: continue
        for (method in imeClass.methods) {
            val instructions = method.implementation?.instructions ?: continue
            if ((method.name == "onStartInputView" || method.name == "onStartInput") &&
                method.parameterTypes == listOf(EDITOR_INFO_TYPE, "Z") &&
                method.returnType == "V"
            ) {
                if (instructions.none { it.isMethodReference(startInputAbiRef) }) {
                    method.addInstructions(0, RuntimeCallEmitter.invoke(startInputCall, "p0 .. p1"))
                }
            } else if (method.name == "onFinishInput" &&
                method.parameterTypes.isEmpty() &&
                method.returnType == "V"
            ) {
                if (instructions.none { it.isMethodReference(finishInputAbiRef) }) {
                    method.addInstructions(0, RuntimeCallEmitter.invoke(finishInputCall, ""))
                }
            }
        }
    }
}

private fun BytecodePatchContext.hookInputConnectionCommitText(
    ownerTypes: Set<String>,
    runtimeReference: String,
) {
    hookInputConnectionTextCall(
        ownerTypes = ownerTypes,
        targetSignature = INPUT_CONNECTION_COMMIT_TEXT_TARGET,
        call = RuntimeCallId.GESTURES_RUNTIME_COMMIT_TEXT,
        runtimeReference = runtimeReference,
    )
}

private fun BytecodePatchContext.hookInputConnectionSetComposingText(
    ownerTypes: Set<String>,
    runtimeReference: String,
) {
    hookInputConnectionTextCall(
        ownerTypes = ownerTypes,
        targetSignature = INPUT_CONNECTION_SET_COMPOSING_TEXT_TARGET,
        call = RuntimeCallId.GESTURES_RUNTIME_SET_COMPOSING_TEXT,
        runtimeReference = runtimeReference,
    )
}

private fun BytecodePatchContext.hookInputConnectionTextCall(
    ownerTypes: Set<String>,
    targetSignature: String,
    call: RuntimeCallId,
    runtimeReference: String,
) {
    for (ownerType in ownerTypes) {
        val mutableClass = mutableClassDefByOrNull(ownerType) ?: continue
        for (method in mutableClass.methods) {
            val instructions = method.implementation?.instructions ?: continue
            val replacements = mutableListOf<Pair<Int, String>>()

            for ((index, instruction) in instructions.withIndex()) {
                if (instruction.isMethodReference(runtimeReference)) {
                    continue
                }
                val regs = instruction.invokeRegisters(targetSignature)
                if (regs != null && regs.size == 3) {
                    val regIc = formatMethodRegister(regs[0], method)
                    val regText = formatMethodRegister(regs[1], method)
                    val regCursor = formatMethodRegister(regs[2], method)
                    val registerExpr = when {
                        regs.all { it <= 15 } -> "$regIc, $regText, $regCursor"
                        regs[1] == regs[0] + 1 &&
                            regs[2] == regs[1] + 1 &&
                            regIc.first() == regCursor.first() -> "$regIc .. $regCursor"
                        else -> continue
                    }
                    val emitted = runCatching {
                        RuntimeCallEmitter.invoke(call, registerExpr)
                    }.getOrNull()
                    if (emitted != null) {
                        replacements.add(index to emitted)
                    }
                }
            }

            for ((index, replacement) in replacements.reversed()) {
                method.replaceInstruction(index, replacement)
            }
        }
    }
}

private fun formatMethodRegister(registerIndex: Int, method: MutableMethod): String {
    val impl = method.implementation ?: return "v$registerIndex"
    val totalRegisters = impl.registerCount
    val isStatic = Modifier.isStatic(method.accessFlags)
    val paramWords = (if (isStatic) 0 else 1) +
        method.parameterTypes.sumOf { if (it == "J" || it == "D") 2 else 1 }
    val locals = totalRegisters - paramWords
    return if (locals >= 0 && registerIndex >= locals) {
        "p${registerIndex - locals}"
    } else {
        "v$registerIndex"
    }
}
