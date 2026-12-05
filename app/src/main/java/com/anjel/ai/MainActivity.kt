package com.anjel.ai

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    companion object {
        private const val PREFS_NAME = "anjel_ai_prefs"
        private const val KEY_API = "gemini_api_key"
        private const val KEY_MODEL = "gemini_model"
        private val MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
        private const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        private val blockedTapTexts = listOf("enviar", "pagar", "confirmar", "comprar")
    }

    private lateinit var apiKeyInput: EditText
    private lateinit var modelSpinner: Spinner
    private lateinit var chatLog: TextView
    private lateinit var promptInput: EditText
    private lateinit var proposalBox: View
    private lateinit var proposalText: TextView

    private val client = GeminiClient()
    private val history = mutableListOf<Pair<String, String>>()
    private var pendingAction: ProposedAction? = null

    data class ProposedAction(
        val action: String,
        val packageName: String = "",
        val text: String = "",
        val forward: Boolean = true,
        val message: String = ""
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        apiKeyInput = findViewById(R.id.apiKeyInput)
        modelSpinner = findViewById(R.id.modelSpinner)
        chatLog = findViewById(R.id.chatLog)
        promptInput = findViewById(R.id.promptInput)
        proposalBox = findViewById(R.id.proposalBox)
        proposalText = findViewById(R.id.proposalText)

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, MODELS)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        modelSpinner.adapter = adapter
        modelSpinner.setSelection(MODELS.indexOf(loadModel()).coerceAtLeast(0))

        findViewById<Button>(R.id.saveKeyButton).setOnClickListener { saveKey() }
        findViewById<Button>(R.id.testButton).setOnClickListener { testConnection() }
        findViewById<Button>(R.id.clearKeyButton).setOnClickListener { clearKey() }
        findViewById<Button>(R.id.openAccessibilityButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(this, "Ative Anjel AI em Acessibilidade.", Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.sendButton).setOnClickListener { sendMessage() }
        findViewById<Button>(R.id.confirmButton).setOnClickListener { executePendingAction() }
        findViewById<Button>(R.id.cancelButton).setOnClickListener {
            pendingAction = null
            proposalBox.visibility = View.GONE
            appendChat("Anjel AI", "Ação cancelada. Nada foi executado.")
        }
        appendChat("Anjel AI", "Olá! Sou a Anjel AI.\n\nCole sua chave da Gemini, escolha o modelo e converse. Se pedir algo no celular, vou propor UMA ação e só executo depois que você confirmar.")
    }

    private fun prefs() = EncryptedSharedPreferences.create(
        this,
        PREFS_NAME,
        MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun loadApiKey(): String = prefs().getString(KEY_API, "").orEmpty()
    private fun loadModel(): String = prefs().getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL

    private fun saveKey() {
        val key = apiKeyInput.text.toString().trim()
        if (key.isEmpty()) {
            Toast.makeText(this, "Cole sua chave da Gemini primeiro.", Toast.LENGTH_SHORT).show()
            return
        }
        prefs().edit().putString(KEY_API, key).putString(KEY_MODEL, modelSpinner.selectedItem.toString()).apply()
        Toast.makeText(this, "Chave salva neste aparelho.", Toast.LENGTH_SHORT).show()
    }

    private fun clearKey() {
        prefs().edit().remove(KEY_API).apply()
        apiKeyInput.setText("")
        Toast.makeText(this, "Chave apagada deste aparelho.", Toast.LENGTH_SHORT).show()
    }

    private fun appendChat(who: String, text: String) {
        chatLog.append("\n\n$who:\n$text")
    }

    private fun systemPrompt(): String = """
        Você é a Anjel AI, uma assistente em português, no celular do usuário.
        Responda de forma natural, como num chat.
        Se o usuário pedir para fazer algo no celular (abrir um app, tocar num botão, voltar ou rolar),
        proponha UMA única próxima ação em um bloco ```json, e nada mais nesse bloco, neste formato:
        {"action": "open_app", "package": "com.exemplo.app", "label": "Abrir o app X"}
        {"action": "tap_text", "text": "Configurações", "label": "Tocar em Configurações"}
        {"action": "go_back", "label": "Voltar"}
        {"action": "scroll", "forward": true, "label": "Rolar para baixo"}
        {"action": "ask_user", "message": "Qual app você quer abrir?", "label": "Perguntar ao usuário"}
        Ações permitidas: open_app, tap_text, go_back, scroll, ask_user.
        Nunca proponha enviar mensagem, pagar, comprar ou confirmar nada.
        Se o pedido não for uma ação no celular, responda normalmente, sem JSON.
    """.trimIndent()

    private fun sendMessage() {
        val text = promptInput.text.toString().trim()
        if (text.isEmpty()) return
        val key = loadApiKey()
        if (key.isEmpty()) {
            appendChat("Anjel AI", "Falta a chave: cole sua chave da Gemini e toque em Salvar chave.")
            return
        }
        promptInput.setText("")
        appendChat("Você", text)
        history.add("user" to text)

        lifecycleScope.launch {
            val model = modelSpinner.selectedItem.toString()
            prefs().edit().putString(KEY_MODEL, model).apply()
            // O texto atual já vai em userText; evite enviá-lo duas vezes no histórico.
            when (val result = client.generate(key, model, systemPrompt(), text, history.dropLast(1).takeLast(10))) {
                is GeminiClient.Result.Ok -> {
                    history.add("model" to result.text)
                    showAnswer(result.text)
                }
                is GeminiClient.Result.Error -> appendChat("Anjel AI", "Não consegui obter uma resposta: ${result.message}")
            }
        }
    }

    private fun showAnswer(answer: String) {
        val proposal = parseProposal(answer)
        if (proposal == null) {
            appendChat("Anjel AI", answer)
            return
        }
        val display = answer.replace(Regex("```json[\\s\\S]*?```"), "")
            .replace(Regex("```[\\s\\S]*?```"), "").trim()
        if (display.isNotEmpty()) appendChat("Anjel AI", display)
        pendingAction = proposal
        proposalText.text = "Ação proposta: ${proposal.action}\n${proposal.message.ifBlank { describe(proposal) }}\n\nToque em Confirmar para executar, ou em Cancelar."
        proposalBox.visibility = View.VISIBLE
    }

    private fun describe(action: ProposedAction): String = when (action.action) {
        "open_app" -> "Abrir o app ${action.packageName}"
        "tap_text" -> "Tocar em \"${action.text}\""
        "go_back" -> "Voltar"
        "scroll" -> if (action.forward) "Rolar para baixo" else "Rolar para cima"
        else -> action.message
    }

    private fun parseProposal(answer: String): ProposedAction? {
        return try {
            val jsonText = Regex("```json\\s*([\\s\\S]*?)```").find(answer)?.groupValues?.get(1)
                ?: Regex("\\{\\s*\"action\"[\\s\\S]*?\\}").find(answer)?.value
                ?: return null
            val json = JSONObject(jsonText)
            val action = json.optString("action")
            if (action !in setOf("open_app", "tap_text", "go_back", "scroll", "ask_user")) return null
            ProposedAction(
                action = action,
                packageName = json.optString("package"),
                text = json.optString("text"),
                forward = json.optBoolean("forward", true),
                message = json.optString("message").ifBlank { json.optString("label") }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun executePendingAction() {
        val action = pendingAction ?: return
        pendingAction = null
        proposalBox.visibility = View.GONE

        if (action.action == "tap_text") {
            val lower = action.text.trim().lowercase()
            if (blockedTapTexts.any(lower::contains)) {
                appendChat("Anjel AI", "Não toco em \"${action.text}\" automaticamente. Toque você mesmo na tela, por segurança.")
                return
            }
        }

        val service = AnjelAccessibilityService.instance
        if (action.action != "open_app" && service == null) {
            appendChat("Anjel AI", "O serviço de acessibilidade não está ativo. Ative em Configurações > Acessibilidade > Anjel AI.")
            return
        }
        if (service != null && service.isBankingApp(service.currentPackage())) {
            appendChat("Anjel AI", "Não vou agir numa tela de banco. Feche o app do banco e tente de novo.")
            return
        }

        val ok = when (action.action) {
            "open_app" -> service?.openApp(action.packageName) ?: run {
                try {
                    val intent = packageManager.getLaunchIntentForPackage(action.packageName)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(intent)
                        true
                    } else false
                } catch (_: Exception) { false }
            }
            "tap_text" -> service?.tapByText(action.text) ?: false
            "go_back" -> service?.goBack() ?: false
            "scroll" -> service?.scroll(action.forward) ?: false
            "ask_user" -> { appendChat("Anjel AI", action.message); true }
            else -> false
        }
        appendChat("Anjel AI", if (ok) "Feito: ${describe(action)}." else "Não consegui executar: ${describe(action)}. Verifique se o serviço está ativo e se o app está aberto.")
    }

    private fun testConnection() {
        val key = apiKeyInput.text.toString().trim().ifEmpty { loadApiKey() }
        if (key.isEmpty()) {
            appendChat("Anjel AI", "Falta a chave: cole sua chave da Gemini para testar a conexão.")
            return
        }
        val model = modelSpinner.selectedItem.toString()
        appendChat("Anjel AI", "Testando conexão com $model…")
        lifecycleScope.launch {
            when (val result = client.generate(key, model, "Responda só com: OK.", "Olá")) {
                is GeminiClient.Result.Ok -> appendChat("Anjel AI", "Conexão OK com $model. A chave e o modelo estão liberados.")
                is GeminiClient.Result.Error -> appendChat("Anjel AI", "Falha no teste: ${result.message}")
            }
        }
    }
}
