package com.anjel.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Serviço de acessibilidade do protótipo Anjel-AI.
 * Todas as ações sensíveis dependem de confirmação na MainActivity.
 */
class AnjelAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AnjelAccessibilityService? = null
            private set

        private val blockedTapTexts = listOf(
            "pagar",
            "confirmar pagamento",
            "confirmar compra",
            "comprar agora",
            "enviar pagamento"
        )

        private val bankingHints = listOf(
            "bank",
            "banco",
            "itau",
            "bradesco",
            "nubank",
            "caixa",
            "santander",
            "inter",
            "picpay"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun currentPackage(): String? =
        rootInActiveWindow?.packageName?.toString()

    fun isBankingApp(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        return bankingHints.any { hint ->
            lower.contains(hint)
        }
    }

    fun listClickableTexts(): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        if (isBankingApp(root.packageName?.toString())) {
            return emptyList()
        }

        val found = mutableListOf<String>()
        collectClickable(root, found)
        return found.distinct().take(50)
    }

    private fun collectClickable(
        node: AccessibilityNodeInfo,
        out: MutableList<String>
    ) {
        val text = node.text?.toString()?.trim().orEmpty()
        val description =
            node.contentDescription?.toString()?.trim().orEmpty()

        if (node.isClickable) {
            val label = text.ifBlank { description }
            if (label.isNotBlank()) {
                out.add(label)
            }
        }

        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { child ->
                collectClickable(child, out)
            }
        }
    }

    fun tapByText(text: String): Boolean {
        val normalized = text.trim().lowercase()

        if (blockedTapTexts.any { blocked ->
                normalized.contains(blocked)
            }) {
            return false
        }

        val root = rootInActiveWindow ?: return false
        if (isBankingApp(root.packageName?.toString())) {
            return false
        }

        return tapRecursive(root, text.trim())
    }

    private fun tapRecursive(
        node: AccessibilityNodeInfo,
        text: String
    ): Boolean {
        val nodeText =
            node.text?.toString()?.trim().orEmpty()

        if (node.isClickable && nodeText == text) {
            return node.performAction(
                AccessibilityNodeInfo.ACTION_CLICK
            )
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (tapRecursive(child, text)) {
                return true
            }
        }

        return false
    }

    fun openApp(packageName: String): Boolean {
        return try {
            val intent =
                packageManager.getLaunchIntentForPackage(packageName)
                    ?: return false

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun goBack(): Boolean =
        performGlobalAction(GLOBAL_ACTION_BACK)

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false

        if (isBankingApp(root.packageName?.toString())) {
            return false
        }

        val action =
            if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }

        return scrollRecursive(root, action)
    }

    private fun scrollRecursive(
        node: AccessibilityNodeInfo,
        action: Int
    ): Boolean {
        if (node.isScrollable && node.performAction(action)) {
            return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (scrollRecursive(child, action)) {
                return true
            }
        }

        return false
    }
}
