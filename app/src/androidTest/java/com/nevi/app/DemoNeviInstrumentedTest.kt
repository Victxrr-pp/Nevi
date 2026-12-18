package com.nevi.app

import android.content.Context
import android.content.Intent
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.nevi.app.data.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * DEMONSTRAÇÃO PRÁTICA da Nevi no emulador — arquitetura anti-flake
 * (run #9: "Mostrar chave" passou no #8 e falhou no #9 com o teclado
 * aberto cobrindo o campo; seletor por descrição + scroll posicional
 * era frágil demais).
 *
 * Princípios:
 * - Seletor primário = testTag estável de produção exposto como
 *   resource-id (By.res). Descrição/texto só como fallback.
 * - Inspeção antes de interagir: elemento precisa existir, estar
 *   habilitado e com bounds inteiramente na viewport antes do clique.
 *   Tentativas limitadas; em falha, registra etapa, screenshot,
 *   hierarquia da UI (dump XML) e motivo — sem loops cegos.
 * - Teclado fechado via InputMethodManager (sem pressBack, que já
 *   fechou o app no run #6 e disputou corrida com o IME no #9).
 * - Testes independentes por área, executáveis isoladamente (o
 *   workflow faz pm clear externo entre suítes; persistência usa
 *   force-stop externo entre fase1/fase2). A classe
 *   DemoNeviInstrumentedTest agrega os cenários em sequência para o
 *   workflow vigente continuar servindo.
 * - Nenhuma chave real: a única chave é FICTÍCIA
 *   ("gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL"); o erro do teste de conexão
 *   é o erro real da API. Conversa com resposta NÃO é demonstrada.
 * - Configurações usa FLAG_SECURE real; o teste limpa a flag só na
 *   janela do emulador para capturar screenshots da demonstração.
 */
abstract class DemoBase {
    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val context: Context = instrumentation.targetContext
    protected val device: UiDevice = UiDevice.getInstance(instrumentation)
    protected val shotDir: File =
        File(context.getExternalFilesDir(null), "demo-screenshots").apply { mkdirs() }

    protected var currentStep: String = "inicio"
    protected var shotPrefix: String = ""

    protected fun log(step: String) {
        File(shotDir, "demo-log.txt").appendText(step + "\n")
    }

    protected fun step(name: String) {
        currentStep = name
        log("ETAPA: $name")
    }

    protected fun shot(name: String) {
        ensureAppForeground()
        device.waitForIdle(1_500)
        Thread.sleep(400)
        val file = File(shotDir, "$shotPrefix$name.png")
        val ok = device.takeScreenshot(file)
        log("screenshot $shotPrefix$name.png ok=$ok bytes=${if (file.exists()) file.length() else -1}")
    }

    /** Diagnóstico completo de falha: etapa, screenshot, hierarquia, motivo. */
    protected fun failWithDump(reason: String): Nothing {
        val safe = currentStep.replace(Regex("[^A-Za-z0-9_-]+"), "_")
        try {
            val dump = File(shotDir, "hierarquia-falha-$safe.xml")
            device.dumpWindowHierarchy(dump)
            log("FALHA etapa=$currentStep motivo=$reason hierarquia=${dump.name} bytes=${dump.length()}")
        } catch (e: Exception) {
            log("FALHA etapa=$currentStep motivo=$reason hierarquia=indisponivel (${e.message})")
        }
        try {
            val file = File(shotDir, "falha-$safe.png")
            device.takeScreenshot(file)
            log("screenshot de falha: ${file.name} bytes=${if (file.exists()) file.length() else -1}")
        } catch (_: Exception) {
        }
        log("estado: pacote=${device.currentPackageName} tela=${device.displayWidth}x${device.displayHeight}")
        throw AssertionError("etapa=$currentStep: $reason")
    }

    protected fun ensureAppForeground() {
        val pkg = device.currentPackageName
        if (pkg == context.packageName) return
        if (pkg == "com.android.systemui") {
            repeat(2) {
                if (device.currentPackageName == context.packageName) return
                log("cortina de notificacoes aberta (SystemUI); fechando com pressBack")
                device.pressBack()
                device.waitForIdle(1_000)
                Thread.sleep(300)
            }
            if (device.currentPackageName == context.packageName) return
        }
        log("app fora de primeiro plano (pacote=${device.currentPackageName}); relancando")
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), 10_000)
        device.waitForIdle(1_500)
    }

    /** Fecha o teclado via IMM — nunca pressBack (runs #6/#9). */
    protected fun hideKeyboard() {
        repeat(3) {
            var hidden = false
            try {
                instrumentation.runOnMainSync {
                    val activity = ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED).firstOrNull()
                    val window = activity?.window
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                        as? InputMethodManager
                    if (window != null && imm != null) {
                        hidden = imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
                    }
                }
            } catch (e: Exception) {
                log("hideKeyboard via IMM falhou: ${e.message}")
            }
            device.waitForIdle(800)
            Thread.sleep(350)
            if (!hidden) return
        }
    }

    protected fun safeVerticalSwipe(fromFraction: Double, toFraction: Double) {
        val w = device.displayWidth
        val h = device.displayHeight
        val fromY = (h * fromFraction.coerceIn(0.30, 0.80)).toInt()
        val toY = (h * toFraction.coerceIn(0.30, 0.80)).toInt()
        device.swipe(w / 2, fromY, w / 2, toY, 18)
        device.waitForIdle(900)
        Thread.sleep(300)
        ensureAppForeground()
    }

    /** Bounds inteiramente dentro da viewport (não só o centro). */
    protected fun fullyVisible(obj: UiObject2): Boolean {
        val b = obj.visibleBounds
        // Bordas tocando o limite = elemento clipado (run #14 suite2:
        // Voltar com bounds y=0..127, centro na status bar, clique
        // engolido). Exigir margem de 1px força rolar até caber.
        return b.width() > 0 && b.height() > 0 &&
            b.left > 0 && b.top > 0 &&
            b.right < device.displayWidth && b.bottom < device.displayHeight
    }

    /**
     * Seletor de testTag tolerante ao formato do resource-id: o Compose
     * pode expor a tag pura ("nevi_message_field") ou qualificada
     * ("com.nevi.app:id/nevi_message_field") conforme a versão; o
     * By.res literal só casa um dos formatos (suspeita do run #12,
     * 21/21 "tela principal nao apareceu" com a Activity exibida).
     */
    protected fun byTag(tag: String): BySelector =
        By.res(Pattern.compile("^(.*:id/)?" + Pattern.quote(tag) + "$"))

    protected fun findByTag(tag: String): UiObject2? =
        device.findObjects(byTag(tag)).firstOrNull()

    protected fun findCandidate(tag: String?, desc: String?, text: String?): UiObject2? {
        // Run #16 (provedores, 3/3): com o chip Meta fora da viewport,
        // a tag some da arvore de acessibilidade e o fallback por
        // texto casava com o rotulo "Meta Model API (sem chave)" do
        // cartao de fallback (bounds 322..1286x84, nao clicavel,
        // checkbox desabilitado) — clique sem efeito, edicao nunca
        // abria. O chip real tem bounds 154..706x168 e, quando
        // visivel, a tag casa (persistencia/fallback passaram).
        // Regra: tag especificada = SO a tag casa; ausencia significa
        // "rolar ate ela aparecer", nunca substituir por texto/desc
        // de outro elemento. Desc/texto so quando nao ha tag, e
        // texto somente exato (contains casa rotulos "(sem chave)").
        if (tag != null) return findByTag(tag)
        if (desc != null) {
            device.findObjects(By.desc(desc)).firstOrNull()?.let { return it }
        }
        if (text != null) {
            device.findObjects(By.text(text)).firstOrNull()?.let { return it }
        }
        return null
    }

    /**
     * Inspeção antes de interagir: rola com gestos seguros até o
     * elemento existir, estar habilitado e inteiramente visível.
     * Tentativas limitadas e diagnosticadas; falha gera dump.
     */
    protected fun ensureVisible(
        tag: String? = null,
        desc: String? = null,
        text: String? = null,
        scroll: Boolean = true
    ): UiObject2 {
        ensureAppForeground()
        hideKeyboard()
        var downScrolls = 0
        var upScrolls = 0
        repeat(24) { attempt ->
            val obj = findCandidate(tag, desc, text)
            if (obj != null && fullyVisible(obj)) {
                // Run #15: durante o fling do scroll os bounds lidos
                // vieram instáveis/reciclados (chip Meta com bounds
                // 322..1286x84 cujo centro cai no chip Groq; switch
                // de fallback "visível" com a tela ainda mostrando o
                // cartão anterior). Só interagir com bounds estáveis
                // em duas leituras consecutivas, conteúdo parado.
                val firstBounds = obj.visibleBounds
                Thread.sleep(450)
                device.waitForIdle(900)
                val again = findCandidate(tag, desc, text)
                if (again != null && fullyVisible(again) &&
                    again.visibleBounds == firstBounds
                ) {
                    log("visivel: tag=$tag desc=$desc texto=$text res=${again.resourceName} textoReal=${again.text} clicavel=${again.isClickable} bounds=${again.visibleBounds} habilitado=${again.isEnabled} tentativas=$attempt")
                    return again
                }
                log(
                    "bounds instaveis: tag=$tag primeira=$firstBounds " +
                        "segunda=${again?.visibleBounds}; aguardando assentar"
                )
                hideKeyboard()
                return@repeat
            }
            if (!scroll) {
                failWithDump("elemento nao visivel sem rolagem: tag=$tag desc=$desc texto=$text bounds=${obj?.visibleBounds}")
            }
            val centerY = obj?.visibleBounds?.centerY()
            when {
                centerY != null && centerY > device.displayHeight * 0.70 ->
                    safeVerticalSwipe(0.72, 0.42)
                centerY != null && centerY < device.displayHeight * 0.30 ->
                    safeVerticalSwipe(0.42, 0.72)
                downScrolls < 6 -> {
                    safeVerticalSwipe(0.72, 0.38); downScrolls++
                }
                upScrolls < 16 -> {
                    safeVerticalSwipe(0.38, 0.72); upScrolls++
                }
                else -> failWithDump(
                    "elemento nao ficou visivel apos rolagem limitada: tag=$tag desc=$desc texto=$text bounds=${obj?.visibleBounds}"
                )
            }
            hideKeyboard()
        }
        failWithDump("elemento nao visivel: tag=$tag desc=$desc texto=$text")
    }

    protected fun clickTag(
        tag: String,
        desc: String? = null,
        text: String? = null,
        scroll: Boolean = true
    ): Boolean {
        val obj = ensureVisible(tag = tag, desc = desc, text = text, scroll = scroll)
        if (!obj.isEnabled) failWithDump("elemento desabilitado: tag=$tag")
        obj.click()
        device.waitForIdle(1_800)
        Thread.sleep(400)
        ensureAppForeground()
        return true
    }

    protected fun clickText(text: String, scroll: Boolean = true): Boolean {
        val obj = ensureVisible(text = text, scroll = scroll)
        if (!obj.isEnabled) failWithDump("texto desabilitado: $text")
        obj.click()
        device.waitForIdle(1_800)
        Thread.sleep(400)
        ensureAppForeground()
        return true
    }

    protected fun waitText(text: String, timeoutMs: Long = 8_000): Boolean =
        device.wait(Until.hasObject(By.textContains(text)), timeoutMs) == true

    protected fun waitTag(tag: String, timeoutMs: Long = 8_000): Boolean =
        device.wait(Until.hasObject(byTag(tag)), timeoutMs) == true

    protected fun typeInTag(tag: String, value: String) {
        val field = ensureVisible(tag = tag)
        field.click()
        device.waitForIdle(900)
        field.setText(value)
        device.waitForIdle(900)
        hideKeyboard()
    }

    protected fun fictitiousKeyVisibleInField(): Boolean =
        device.findObjects(By.clazz("android.widget.EditText"))
            .filter { fullyVisible(it) }
            .any { (it.text ?: "").contains("DEMO_FICTICIA") }

    protected fun clearSecureFlagForDemo() {
        instrumentation.runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .forEach { it.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
        log("FLAG_SECURE limpa apenas no emulador de demonstracao")
        Thread.sleep(350)
    }

    /** Sinais reais da tela principal (tag, descrições e textos). */
    protected fun mainScreenSignal(): String? {
        if (findByTag("nevi_message_field") != null) return "tag=nevi_message_field"
        if (findByTag("nevi_open_settings") != null) return "tag=nevi_open_settings"
        if (device.findObjects(By.desc("Configurações")).isNotEmpty()) return "desc=Configurações"
        if (device.findObjects(By.desc("Menu")).isNotEmpty()) return "desc=Menu"
        if (device.findObjects(By.textContains("Digite algo")).isNotEmpty()) return "texto=Digite algo"
        if (device.findObjects(By.textContains("Nevi está")).isNotEmpty()) return "texto=Nevi está"
        return null
    }

    /** Registra ids/textos visíveis para diagnosticar seletor x árvore real. */
    protected fun logVisibleTree(root: UiObject2?, depth: Int = 0, budget: IntArray = intArrayOf(80)) {
        if (root == null || budget[0] <= 0 || depth > 12) return
        budget[0]--
        val res = root.resourceName
        val txt = root.text
        val desc = root.contentDescription
        if (res != null || !txt.isNullOrBlank() || !desc.isNullOrBlank()) {
            log("arvore d=$depth res=$res texto=$txt desc=$desc bounds=${root.visibleBounds}")
        }
        root.children.forEach { logVisibleTree(it, depth + 1, budget) }
    }

    protected fun launchApp() {
        step("lancar-app")
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ?: failWithDump("sem launch intent para ${context.packageName}")
        context.startActivity(intent)
        val deadline = System.currentTimeMillis() + 45_000
        var attempt = 0
        while (System.currentTimeMillis() < deadline) {
            attempt++
            device.waitForIdle(1_500)
            val signal = mainScreenSignal()
            log(
                "launchApp tentativa=$attempt pacote=${device.currentPackageName} " +
                    "sinal=$signal"
            )
            if (signal != null && device.currentPackageName == context.packageName) {
                Thread.sleep(600)
                return
            }
            Thread.sleep(1_000)
        }
        // Falha com evidência completa (run #12 não salvou nada porque
        // era assertTrue puro): screenshot + hierarquia + árvore no log.
        logVisibleTree(device.findObject(By.pkg(context.packageName).depth(0)))
        failWithDump(
            "tela principal nao apareceu em 45s (pacote=${device.currentPackageName})"
        )
    }

    protected fun openSettings(captureSecureBlock: Boolean = false) {
        step("abrir-configuracoes")
        hideKeyboard()
        // Configurações moram no rodapé do menu lateral (barra-orbe
        // 2026-12-17): abrir o menu primeiro, mesmo testTag.
        if (findByTag("nevi_open_settings")?.let { fullyVisible(it) } != true) {
            clickTag("nevi_menu", desc = "Menu", scroll = false)
            assertTrue("menu nao abriu p/ configuracoes", waitTag("nevi_open_settings", 10_000))
        }
        clickTag("nevi_open_settings", desc = "Configurações", scroll = false)
        assertTrue("configuracoes nao abriram", waitText("Aparência", 10_000))
        if (captureSecureBlock) shot("06a-configuracoes-flag-secure-bloqueio-real")
        clearSecureFlagForDemo()
    }

    protected fun slug(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    protected fun selectProvider(displayName: String) {
        step("selecionar-provedor-$displayName")
        // Demo #56 (modernização barra-orbe): com os insets de área
        // segura, o conteúdo de Configurações desceu e o campo de
        // modelo ficou abaixo da viewport ao clicar no chip — fora
        // da viewport ele some da árvore de acessibilidade (mesmo
        // padrão dos runs #16/#17), então esperar a tag sem rolar
        // falhava mesmo com a edição aberta. Rolar até o campo
        // (ensureVisible) e só então conferir o rótulo; o assert
        // final é o mesmo, sem enfraquecer.
        fun edicaoAberta(): Boolean {
            ensureVisible(tag = "nevi_model_field")
            return waitText("Modelo de $displayName", 5_000)
        }
        clickTag("nevi_provider_chip_" + slug(displayName), text = displayName)
        var abriu = edicaoAberta()
        if (!abriu) {
            // Run #15: clique com bounds instáveis caiu no chip
            // vizinho (edição continuou no provedor anterior, provado
            // pelo centro dos bounds logados). Uma segunda tentativa
            // inspecionada com o scroll assentado — mesmo padrão do
            // backToChat; o assert final é o mesmo.
            log("edicao de $displayName nao abriu no 1o clique; reinspecionando e clicando de novo")
            clickTag("nevi_provider_chip_" + slug(displayName), text = displayName)
            abriu = edicaoAberta()
        }
        if (!abriu) failWithDump("edicao de $displayName nao abriu")
        Thread.sleep(500)
    }

    /**
     * "Usar este provedor" com reinspecao, mesmo padrao do
     * selectProvider/fallback. Run #17 (isolado): os primeiros
     * cliques nao registraram sistematicamente (Meta/Cerebras/
     * Fireworks/OpenRouter "nao abriu no 1o clique") e o clique em
     * nevi_use_provider tambem nao registrou — sem retry, o assert
     * de feedback falhou, embora o mesmo fluxo passasse nas suites.
     * Em producao o clique e sincrono (persiste + providerMessage +
     * botao desabilita, pois enabled = editing != active): se o
     * feedback nao veio e o botao continua habilitado, o clique nao
     * registrou e reclicar e idempotente. Assert final identico,
     * agora com dump de hierarquia em falha.
     */
    /**
     * Le o feedback do cartao do provedor pela tag estavel
     * nevi_provider_message, com texto EXATO e sincronizacao de
     * idle entre leituras. Run #18 (provedores, isolado e suite2):
     * o clique em "Usar este provedor" REGISTROU (provedorPersistido
     * =META, botao desabilitado, "Ativo agora: Meta..." na
     * hierarquia e a mensagem "agora e o provedor ativo" visivel
     * nos pixels do screenshot de falha), mas a busca
     * By.textContains na arvore de acessibilidade nunca viu a
     * mensagem — a hierarquia capturada segundos antes do
     * screenshot ainda mostrava o feedback anterior ("Modelo ...
     * salvo"), ou seja, a arvore estava atrasada em relacao a tela
     * renderizada apos o cenario longo (listagem + 6 trocas de
     * provedor). Nao era bug de persistencia/selecao. Ler pela tag
     * com waitForIdle entre polls forca a arvore a assentar e o
     * texto exato e mais forte que o contains anterior.
     */
    protected fun waitProviderMessage(expected: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        var observed: String? = null
        while (System.currentTimeMillis() < deadline) {
            device.waitForIdle(600)
            val text = try {
                findByTag("nevi_provider_message")?.text
            } catch (e: Exception) {
                log("waitProviderMessage: leitura falhou: ${e.message}")
                null
            }
            if (text != observed) {
                observed = text
                log("providerMessage observado=$observed esperado=$expected")
            }
            if (text == expected) return true
            Thread.sleep(350)
        }
        return false
    }

    /**
     * Salvar modelo com reinspecao do estado real, mesmo padrao do
     * usarProvedor/selectProvider/fallback. Run #19 (provedores
     * ISOLADO; suíte 1 e 2 passaram o mesmo cenário): apos clicar
     * na sugestao muse-spark-1.2 e em "Salvar modelo", o
     * waitProviderMessage de 12s nunca observou texto algum no no
     * nevi_provider_message (nenhuma linha "providerMessage
     * observado=" no log — no ausente/texto nulo o tempo todo) e o
     * assertTrue puro abortou sem dump e sem conferir o modelo
     * persistido. Em producao o clique e sincrono (persiste via
     * ProviderManager + providerMessage no mesmo onClick) e o
     * LaunchedEffect(editingProvider) que limpa a mensagem roda na
     * troca de provedor, segundos antes; logo, mensagem ausente =
     * clique em salvar (ou na sugestao) nao registrou — padrao ja
     * provado nos runs #15/#17 (primeiros cliques nao registram
     * sistematicamente no cenario longo). Nao e bug de
     * persistencia: nas suítes o mesmo fluxo salvou e persistiu.
     * Correcao: se a confirmacao nao veio, reinspecionar o estado
     * real (modelo persistido, texto do campo, mensagem observada,
     * botao habilitado), reclicar a sugestao se o campo nao tem o
     * modelo, reclicar salvar (idempotente) e exigir a MESMA
     * mensagem exata + modelo persistido igual. Falha final gera
     * dump (screenshot + hierarquia), nao assert cego.
     */
    protected fun salvarModeloConfirmado(
        displayName: String,
        provider: ProviderId,
        model: String
    ) {
        val expected = "Modelo de $displayName salvo: $model"
        clickTag("nevi_save_model", text = "Salvar modelo")
        var salvou = waitProviderMessage(expected, 8_000)
        if (!salvou) {
            val persistido = ProviderManager.getSelectedModel(context, provider)
            val campo = try {
                findByTag("nevi_model_field")?.text
            } catch (e: Exception) {
                log("salvarModelo: leitura do campo falhou: ${e.message}")
                null
            }
            val mensagem = try {
                findByTag("nevi_provider_message")?.text
            } catch (e: Exception) {
                null
            }
            val botaoHabilitado = try {
                findByTag("nevi_save_model")?.isEnabled
            } catch (e: Exception) {
                null
            }
            log(
                "modelo $displayName nao confirmou no 1o clique; " +
                    "persistido=$persistido campo=$campo " +
                    "mensagem=$mensagem botaoHabilitado=$botaoHabilitado"
            )
            if (campo != model) {
                // Sugestao nao registrou: o campo nao tem o modelo.
                clickTag(
                    "nevi_model_suggestion_" + slug(model),
                    text = model
                )
            }
            // Salvar de novo e idempotente: se o 1o clique nao
            // registrou, este registra; se registrou e so o
            // feedback se perdeu, este regenera a mensagem exata.
            clickTag("nevi_save_model", text = "Salvar modelo")
            salvou = waitProviderMessage(expected, 12_000)
        }
        log("modelo $displayName salvo confirmado=$salvou")
        if (!salvou) failWithDump("modelo $displayName nao salvou")
        assertEquals(
            model,
            ProviderManager.getSelectedModel(context, provider)
        )
    }

    protected fun usarProvedor(displayName: String, provider: ProviderId) {
        clickTag("nevi_use_provider", text = "Usar este provedor")
        var ativa = waitProviderMessage(
            "$displayName agora é o provedor ativo.", 8_000
        )
        if (!ativa) {
            val botaoHabilitado = try {
                findByTag("nevi_use_provider")?.isEnabled
            } catch (e: Exception) {
                log("usarProvedor: leitura do botao falhou: ${e.message}")
                null
            }
            val persistido = ProviderManager.getSelectedProvider(context)
            log(
                "$displayName nao confirmou ativo no 1o clique; " +
                    "botaoHabilitado=$botaoHabilitado " +
                    "provedorPersistido=$persistido"
            )
            // So reclicar se o clique comprovadamente nao registrou
            // (botao ainda habilitado E nada persistido). Se ja
            // persistiu, o que falta e a arvore assentar — reclicar
            // num botao desabilitado nao prova nada.
            if (botaoHabilitado == true && persistido != provider) {
                clickTag("nevi_use_provider", text = "Usar este provedor")
            }
            ativa = waitProviderMessage(
                "$displayName agora é o provedor ativo.", 12_000
            )
        }
        log("$displayName virou provedor ativo=$ativa")
        if (!ativa) failWithDump("$displayName nao virou provedor ativo")
        // Confirmacoes adicionais de estado estavel (alem da
        // mensagem): rotulo "Ativo agora" e persistencia.
        // Demo #33 attempt2 (suite2-provedores): mensagem exata
        // observada e virouAtivo=true, mas rotulo=null — o rotulo
        // fica ACIMA dos chips/campo de modelo no cartao e, com a
        // tela rolada ate o botao "Usar este provedor", sai da
        // viewport e da arvore de acessibilidade (mesmo padrao dos
        // runs #16/#17). findByTag cru nao prova ausencia: rolar
        // ate o rotulo com ensureVisible (como a fase 2 da
        // persistencia ja faz) e so entao ler o texto.
        val rotuloAtivo = ensureVisible(tag = "nevi_active_provider").text
        log("rotulo ativo apos usarProvedor=$rotuloAtivo")
        if (rotuloAtivo?.startsWith("Ativo agora: $displayName") != true) {
            failWithDump(
                "rotulo Ativo agora nao confirma $displayName: $rotuloAtivo"
            )
        }
        assertEquals(provider, ProviderManager.getSelectedProvider(context))
    }

    /** Estado conhecido: chave fictícia da Groq digitada e salva. */
    protected fun ensureGroqFictitiousKeySaved() {
        openSettings()
        selectProvider("Groq")
        step("salvar-chave-ficticia-groq")
        typeInTag("nevi_key_field", "gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL")
        clickTag("nevi_save_key", text = "Salvar Chave")
        assertTrue("salvar chave ficticia falhou", waitText("Chave salva criptografada", 20_000))
    }

    protected fun backToChat() {
        step("voltar-ao-chat")
        hideKeyboard()
        // Seta no topo da coluna rolavel: ensureVisible rola ate os
        // bounds ficarem inteiramente na viewport antes de clicar.
        clickTag("nevi_settings_back", desc = "Voltar")
        var voltou = waitTag("nevi_message_field", 10_000)
        if (!voltou && findByTag("nevi_settings_back") != null) {
            // Ainda em Configurações (clique não registrou): uma
            // segunda tentativa inspecionada, não loop cego.
            log("voltar-ao-chat: ainda em configuracoes, clicando de novo")
            clickTag("nevi_settings_back", desc = "Voltar")
            voltou = waitTag("nevi_message_field", 10_000)
        }
        assertTrue(
            "nao voltou ao chat",
            voltou && waitTag("nevi_send", 5_000)
        )
    }

    // ---------- Cenários independentes ----------

    fun cenarioAberturaNavegacao() {
        step("abertura")
        launchApp()
        shot("01-abertura-tela-principal")
        step("drawer-nova-conversa")
        clickTag("nevi_menu", desc = "Menu", scroll = false)
        assertTrue(waitTag("nevi_search_field", 10_000))
        // Sem duplicação: o menu não tem botão "Nova conversa"
        // (fica só o + da barra-orbe, nevi_new_chat_top).
        assertTrue("botao duplicado no menu", findByTag("nevi_new_chat") == null)
        shot("02-drawer-conversas")
        device.pressBack()
        assertTrue(waitTag("nevi_new_chat_top", 10_000))
        clickTag("nevi_new_chat_top", desc = "Nova conversa", scroll = false)
        Thread.sleep(900)
        shot("03-nova-conversa")
        step("envio-sem-chave")
        typeInTag("nevi_message_field", "Oi Nevi, voce esta ai?")
        shot("04-mensagem-digitada")
        clickTag("nevi_send", desc = "Enviar", scroll = false)
        val semChave = waitText("esqueceu de me dar a chave", 30_000)
        log("erro sem chave exibido=$semChave")
        shot("05-erro-sem-chave")
        assertTrue("erro de sem chave nao exibido", semChave)
    }

    fun cenarioConfiguracoesChaves() {
        launchApp()
        openSettings(captureSecureBlock = true)
        shot("06-configuracoes-aparencia")
        step("temas")
        clickTag("nevi_theme_light", text = "Claro")
        Thread.sleep(700)
        shot("07-tema-claro")
        clickTag("nevi_theme_dark", text = "Escuro")
        Thread.sleep(700)
        shot("08-tema-escuro")
        step("provedores-visao-geral")
        ensureVisible(text = "Provedor ativo")
        shot("09-provedores-visao-geral")
        selectProvider("Groq")
        step("digitar-chave-ficticia")
        typeInTag("nevi_key_field", "gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL")
        ensureVisible(tag = "nevi_save_key", text = "Salvar Chave")
        shot("10-groq-chave-ficticia-mascarada")
        assertTrue("chave ficticia visivel mascarada", !fictitiousKeyVisibleInField())
        step("mostrar-ocultar-chave")
        clickTag("nevi_toggle_key_visibility", desc = "Mostrar chave")
        Thread.sleep(450)
        val revelada = fictitiousKeyVisibleInField()
        log("mostrar chave revelou no campo (sem screenshot revelado)=$revelada")
        assertTrue("mostrar chave nao revelou", revelada)
        clickTag("nevi_toggle_key_visibility", desc = "Ocultar chave")
        Thread.sleep(450)
        assertTrue("ocultar chave nao mascarou de novo", !fictitiousKeyVisibleInField())
        shot("11-groq-chave-ficticia-mascarada-apos-mostrar-ocultar")
        step("salvar-chave")
        clickTag("nevi_save_key", text = "Salvar Chave")
        val salvou = waitText("Chave salva criptografada", 20_000)
        log("chave ficticia salva=$salvou")
        shot("12-groq-chave-salva")
        assertTrue("salvar chave ficticia falhou", salvou)
    }

    fun cenarioConexaoGroq() {
        launchApp()
        ensureGroqFictitiousKeySaved()
        step("testar-chave-api-real")
        clickTag("nevi_test_key", text = "Testar chave na API")
        val recusada = waitText("recusada", 60_000)
        val semConexao = if (!recusada) waitText("erro na conexão", 5_000) else false
        val aceita = waitText("aceita pela API", 1_000)
        log("teste chave ficticia: recusada=$recusada semConexao=$semConexao aceita=$aceita")
        shot("13-groq-teste-chave-ficticia-erro-real")
        assertTrue("chave ficticia vazou na interface", !fictitiousKeyVisibleInField())
        assertTrue("chave ficticia nao pode ser aceita", !aceita)
        assertTrue("erro real do teste de chave nao exibido", recusada || semConexao)
    }

    fun cenarioProvedoresModelos() {
        launchApp()
        ensureGroqFictitiousKeySaved()
        step("listar-modelos-groq")
        clickTag("nevi_list_models", text = "Listar modelos da Groq")
        val listagemFalhou = waitText("Não consegui listar", 60_000) ||
            waitText("não retornou modelos", 5_000)
        log("listagem com chave ficticia falhou como esperado=$listagemFalhou")
        shot("14-groq-listagem-modelos-sem-chave-real")
        step("modelo-groq")
        clickTag(
            "nevi_model_suggestion_" + slug("openai/gpt-oss-120b"),
            text = "openai/gpt-oss-120b"
        )
        salvarModeloConfirmado("Groq", ProviderId.GROQ, "openai/gpt-oss-120b")
        assertEquals(
            "openai/gpt-oss-120b",
            ProviderManager.getSelectedModel(context, ProviderId.GROQ)
        )
        shot("15-groq-modelo-selecionado")
        val outros = listOf(
            "Meta Model API" to "16-provedor-meta-model-api",
            "Cerebras" to "17-provedor-cerebras",
            "Together AI" to "18-provedor-together-ai",
            "Fireworks AI" to "19-provedor-fireworks-ai",
            "OpenRouter" to "20-provedor-openrouter"
        )
        for ((nome, foto) in outros) {
            selectProvider(nome)
            shot(foto)
        }
        step("meta-ativa-modelo-manual")
        selectProvider("Meta Model API")
        clickTag(
            "nevi_model_suggestion_" + slug("muse-spark-1.2"),
            text = "muse-spark-1.2"
        )
        // Confirmar o salvamento ANTES de usar o provedor garante
        // que o feedback de slot unico nao sera sobrescrito fora
        // de ordem (run #18); reinspecao se nao confirmar (#19).
        salvarModeloConfirmado("Meta Model API", ProviderId.META, "muse-spark-1.2")
        usarProvedor("Meta Model API", ProviderId.META)
        assertEquals(
            "muse-spark-1.2",
            ProviderManager.getSelectedModel(context, ProviderId.META)
        )
        shot("21-meta-ativa-modelo-manual")
    }

    fun cenarioFallback() {
        launchApp()
        openSettings()
        step("fallback-consentimento")
        ensureVisible(tag = "nevi_fallback_switch", text = "Fallback")
        shot("23-fallback-estado-inicial")
        val switch = ensureVisible(tag = "nevi_fallback_switch")
        if (!switch.isChecked) {
            switch.click()
            device.waitForIdle(1_500)
        }
        var ligou = waitText("Fallback ligado", 6_000)
        if (!ligou) {
            // Run #15 (2 de 3): clique durante o fling do scroll não
            // registrou no switch. Reinspecionar o estado real; só
            // clicar de novo se continua desligado. Assert final igual.
            val retry = ensureVisible(tag = "nevi_fallback_switch")
            log("fallback nao ligou no 1o clique; switch marcado=${retry.isChecked}")
            if (!retry.isChecked) {
                retry.click()
                device.waitForIdle(1_500)
            }
            ligou = waitText("Fallback ligado", 10_000)
        }
        log("fallback ligado=$ligou")
        if (!ligou) failWithDump("fallback nao ligou")
        assertTrue(
            "fallback nao persistiu ligado",
            ProviderManager.getFallbackSettings(context).enabled
        )
        for (nome in listOf("Groq", "Cerebras")) {
            var box = ensureVisible(tag = "nevi_fallback_provider_" + slug(nome))
            if (!box.isChecked) {
                box.click()
                device.waitForIdle(1_200)
                box = ensureVisible(tag = "nevi_fallback_provider_" + slug(nome))
            }
            if (!box.isChecked) {
                log("autorizado $nome nao marcou no 1o clique; clicando de novo")
                box.click()
                device.waitForIdle(1_200)
                box = ensureVisible(tag = "nevi_fallback_provider_" + slug(nome))
            }
            assertTrue("autorizado $nome nao marcado", box.isChecked)
        }
        ensureVisible(text = "Fallback entre provedores")
        shot("24-fallback-ligado-autorizados")
    }

    fun cenarioExclusaoVazamento() {
        launchApp()
        ensureGroqFictitiousKeySaved()
        step("apagar-chave-ficticia")
        clickTag("nevi_delete_key", text = "Apagar chave de Groq")
        val apagou = waitText("Chave de Groq apagada", 20_000)
        log("chave ficticia apagada=$apagou")
        shot("22-groq-chave-apagada")
        assertTrue("apagar chave ficticia falhou", apagou)
        assertTrue("chave ficticia visivel apos apagar", !fictitiousKeyVisibleInField())
        step("verificar-vazamento-logcat")
        val logcat = try {
            device.executeShellCommand("logcat -d -t 2000")
        } catch (e: Exception) {
            log("logcat nao capturavel: ${e.message}")
            ""
        }
        val linhasComChave = logcat.lines().filter { it.contains("DEMO_FICTICIA") }
        val foraDoFramework = linhasComChave.filterNot {
            it.contains(" UiDevice:") || it.contains(" UiObject2:") ||
                it.contains(" TestRunner:")
        }
        log("chave ficticia no logcat: total=${linhasComChave.size} foraDoFrameworkDeTeste=${foraDoFramework.size}")
        assertTrue(
            "chave ficticia vazou no logcat fora do framework de teste",
            foraDoFramework.isEmpty()
        )
    }

    fun cenarioPersistenciaFase1() {
        launchApp()
        ensureGroqFictitiousKeySaved()
        backToChat()
        step("mensagem-persistida")
        typeInTag("nevi_message_field", "Mensagem de demonstracao persistida")
        clickTag("nevi_send", desc = "Enviar", scroll = false)
        val erroReal = waitText("recusada", 60_000) || waitText("erro na conexão", 5_000)
        val bolha = waitText("Mensagem de demonstracao persistida", 10_000)
        log("mensagem persistida: bolha=$bolha erroReal=$erroReal")
        shot("13b-mensagem-persistida-erro-real")
        assertTrue("mensagem enviada nao apareceu na conversa", bolha)
        assertTrue("erro real da API nao exibido no chat", erroReal)
        // Provedor/modelo persistidos conferidos na fase2.
        openSettings()
        selectProvider("Meta Model API")
        clickTag(
            "nevi_model_suggestion_" + slug("muse-spark-1.2"),
            text = "muse-spark-1.2"
        )
        // Confirmar o salvamento ANTES de usar o provedor garante
        // que o feedback de slot unico nao sera sobrescrito fora
        // de ordem (run #18); reinspecao se nao confirmar (#19).
        salvarModeloConfirmado("Meta Model API", ProviderId.META, "muse-spark-1.2")
        usarProvedor("Meta Model API", ProviderId.META)
        assertEquals(
            "muse-spark-1.2",
            ProviderManager.getSelectedModel(context, ProviderId.META)
        )
        backToChat()
        shot("25-chat-antes-de-fechar")
        device.pressHome()
        Thread.sleep(700)
        log("FIM PERSISTENCIA FASE1 - workflow mata o processo (force-stop externo)")
    }

    fun cenarioPersistenciaFase2() {
        step("persistencia-fase2-reabertura")
        launchApp()
        val conversaPreservada = waitText("Mensagem de demonstracao persistida", 30_000)
        val persistidaNoBanco = runBlocking {
            val db = AppDatabase.getDatabase(context)
            db.conversationDao().getAllConversations().first().any { conv ->
                db.messageDao().getMessagesOnce(conv.id)
                    .any { it.content == "Mensagem de demonstracao persistida" }
            }
        }
        log("conversa preservada apos relancar: tela=$conversaPreservada banco=$persistidaNoBanco")
        shot("26-reabertura-conversa-preservada")
        assertTrue("mensagem nao persistiu no banco apos force-stop", persistidaNoBanco)
        assertTrue("conversa nao preservada apos relancar", conversaPreservada)
        assertEquals(ProviderId.META, ProviderManager.getSelectedProvider(context))
        assertEquals(
            "muse-spark-1.2",
            ProviderManager.getSelectedModel(context, ProviderId.META)
        )
        log("persistencia conferida: provedor=META modelo=muse-spark-1.2")
        openSettings()
        // Run #17 (3/3): busca por texto exato "Ativo agora" nunca
        // casa o texto composto real ("Ativo agora: Meta Model API
        // · modelo muse-spark-1.2", visivel na hierarquia da
        // falha). Buscar pela tag estavel e conferir o texto
        // completo exato — assert mais forte, sem contains generico.
        val ativo = ensureVisible(tag = "nevi_active_provider")
        val textoAtivo = ativo.text
        log("configuracoes reabrem no provedor persistido: texto=$textoAtivo")
        shot("27-persistencia-configuracoes")
        assertEquals(
            "provedor persistido nao exibido",
            "Ativo agora: Meta Model API · modelo muse-spark-1.2",
            textoAtivo
        )
    }
}

@RunWith(AndroidJUnit4::class)
class DemoAberturaNavegacaoTest : DemoBase() {
    @Test fun aberturaENavegacao() { shotPrefix = "abertura-"; cenarioAberturaNavegacao() }
}

@RunWith(AndroidJUnit4::class)
class DemoConfiguracoesChavesTest : DemoBase() {
    @Test fun configuracoesEChaves() { shotPrefix = "chaves-"; cenarioConfiguracoesChaves() }
}

@RunWith(AndroidJUnit4::class)
class DemoConexaoGroqTest : DemoBase() {
    @Test fun conexaoRealGroqChaveFicticia() { shotPrefix = "conexao-"; cenarioConexaoGroq() }
}

@RunWith(AndroidJUnit4::class)
class DemoProvedoresModelosTest : DemoBase() {
    @Test fun selecaoProvedoresModelos() { shotPrefix = "provedores-"; cenarioProvedoresModelos() }
}

@RunWith(AndroidJUnit4::class)
class DemoFallbackTest : DemoBase() {
    @Test fun fallbackEConsentimento() { shotPrefix = "fallback-"; cenarioFallback() }
}

@RunWith(AndroidJUnit4::class)
class DemoExclusaoVazamentoTest : DemoBase() {
    @Test fun exclusaoEVerificacaoVazamento() { shotPrefix = "exclusao-"; cenarioExclusaoVazamento() }
}

@RunWith(AndroidJUnit4::class)
class DemoPersistenciaFase1Test : DemoBase() {
    @Test fun persistenciaFase1() { shotPrefix = "persistencia-"; cenarioPersistenciaFase1() }
}

@RunWith(AndroidJUnit4::class)
class DemoPersistenciaFase2Test : DemoBase() {
    @Test fun persistenciaFase2() { shotPrefix = "persistencia-"; cenarioPersistenciaFase2() }
}

/**
 * Agregadora para o workflow vigente (fase1/fase2 com force-stop
 * externo entre elas): executa os cenários independentes em sequência.
 * A validação formal é por teste isolado + suíte completa duas vezes
 * (workflow v4 em hidden_files).
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DemoNeviInstrumentedTest : DemoBase() {
    @Test
    fun fase1DemonstracaoCompleta() {
        log("DEMONSTRACAO NEVI - suite agregada fase1 (app real, sem chave real)")
        cenarioAberturaNavegacao()
        cenarioConfiguracoesChaves()
        cenarioConexaoGroq()
        // Mensagem persistida + Meta ativa (prepara a fase2).
        backToChat()
        step("mensagem-persistida-suite")
        typeInTag("nevi_message_field", "Mensagem de demonstracao persistida")
        clickTag("nevi_send", desc = "Enviar", scroll = false)
        val erroReal = waitText("recusada", 60_000) || waitText("erro na conexão", 5_000)
        assertTrue(
            "mensagem enviada nao apareceu na conversa",
            waitText("Mensagem de demonstracao persistida", 10_000)
        )
        assertTrue("erro real da API nao exibido no chat", erroReal)
        shot("13b-mensagem-persistida-erro-real")
        openSettings()
        cenarioProvedoresModelosSemLaunch()
        cenarioExclusaoSemLaunch()
        cenarioFallbackSemLaunch()
        backToChat()
        shot("25-chat-antes-de-fechar")
        device.pressHome()
        Thread.sleep(700)
        log("FIM DA FASE1 - workflow deve matar o processo e rodar a fase2")
    }

    // Variantes sem relançar o app (já estamos em Configurações).
    private fun cenarioProvedoresModelosSemLaunch() {
        step("listar-modelos-groq-suite")
        selectProvider("Groq")
        clickTag("nevi_list_models", text = "Listar modelos da Groq")
        waitText("Não consegui listar", 60_000)
        shot("14-groq-listagem-modelos-sem-chave-real")
        clickTag(
            "nevi_model_suggestion_" + slug("openai/gpt-oss-120b"),
            text = "openai/gpt-oss-120b"
        )
        salvarModeloConfirmado("Groq", ProviderId.GROQ, "openai/gpt-oss-120b")
        assertEquals(
            "openai/gpt-oss-120b",
            ProviderManager.getSelectedModel(context, ProviderId.GROQ)
        )
        shot("15-groq-modelo-selecionado")
        for ((nome, foto) in listOf(
            "Meta Model API" to "16-provedor-meta-model-api",
            "Cerebras" to "17-provedor-cerebras",
            "Together AI" to "18-provedor-together-ai",
            "Fireworks AI" to "19-provedor-fireworks-ai",
            "OpenRouter" to "20-provedor-openrouter"
        )) {
            selectProvider(nome)
            shot(foto)
        }
        selectProvider("Meta Model API")
        clickTag(
            "nevi_model_suggestion_" + slug("muse-spark-1.2"),
            text = "muse-spark-1.2"
        )
        // Confirmar o salvamento ANTES de usar o provedor garante
        // que o feedback de slot unico nao sera sobrescrito fora
        // de ordem (run #18); reinspecao se nao confirmar (#19).
        salvarModeloConfirmado("Meta Model API", ProviderId.META, "muse-spark-1.2")
        usarProvedor("Meta Model API", ProviderId.META)
        assertEquals(
            "muse-spark-1.2",
            ProviderManager.getSelectedModel(context, ProviderId.META)
        )
        shot("21-meta-ativa-modelo-manual")
    }

    private fun cenarioExclusaoSemLaunch() {
        step("apagar-chave-ficticia-suite")
        selectProvider("Groq")
        clickTag("nevi_delete_key", text = "Apagar chave de Groq")
        assertTrue("apagar chave ficticia falhou", waitText("Chave de Groq apagada", 20_000))
        shot("22-groq-chave-apagada")
    }

    private fun cenarioFallbackSemLaunch() {
        step("fallback-suite")
        ensureVisible(tag = "nevi_fallback_switch", text = "Fallback")
        shot("23-fallback-desligado-por-padrao")
        val switch = ensureVisible(tag = "nevi_fallback_switch")
        if (!switch.isChecked) {
            switch.click()
            device.waitForIdle(1_500)
        }
        assertTrue("fallback nao ligou", waitText("Fallback ligado", 10_000))
        for (nome in listOf("Groq", "Cerebras")) {
            val box = ensureVisible(tag = "nevi_fallback_provider_" + slug(nome))
            if (!box.isChecked) {
                box.click()
                device.waitForIdle(1_200)
            }
        }
        ensureVisible(text = "Fallback entre provedores")
        shot("24-fallback-ligado-autorizados")
    }

    @Test
    fun fase2VerificacaoPersistencia() {
        log("FASE2 - reabertura apos morte do processo (force-stop externo)")
        cenarioPersistenciaFase2()
        // Na suíte agregada a fase1 também ligou fallback e apagou a
        // chave: conferir os dois persistidos.
        val fallback = ProviderManager.getFallbackSettings(context)
        assertTrue("fallback nao persistiu ligado", fallback.enabled)
        assertTrue(
            "autorizados nao persistiram: ${fallback.allowedOrder}",
            fallback.allowedOrder.containsAll(listOf(ProviderId.GROQ, ProviderId.CEREBRAS))
        )
        runBlocking {
            assertNull(KeyManager.getApiKey(context, ProviderId.GROQ))
        }
        ensureVisible(text = "Fallback entre provedores")
        shot("28-persistencia-fallback")
        log("FIM DA DEMONSTRACAO")
        log("Real: interface, navegacao, erro sem chave, cofre, selecao, fallback, persistencia.")
        log("Ficticio: a chave digitada. Erro do teste de chave e real; sucesso nao demonstrado.")
        log("Depende do aparelho/chaves do usuario: conversa com resposta e historico real.")
    }
}
