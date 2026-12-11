package com.nevi.app

import android.content.Intent
import android.view.WindowInsets
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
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

/**
 * DEMONSTRAÇÃO PRÁTICA da Nevi no emulador (GitHub Actions).
 *
 * Dirige o aplicativo REAL (mesmo APK debug da branch) pela interface,
 * com UiAutomator, e salva screenshots nomeados de cada etapa em
 * getExternalFilesDir()/demo-screenshots para upload como artefato.
 *
 * Honestidade da demonstração:
 * - Nenhuma chave real é usada. A única chave digitada é FICTÍCIA
 *   ("gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL"), só para mostrar o fluxo de
 *   salvar/mascarar/testar/apagar. O "Testar chave na API" faz a chamada
 *   real ao provedor com essa chave inválida e o erro exibido é o erro
 *   real da API/validação — nunca uma conexão bem-sucedida.
 * - Conversa com resposta da Nevi NÃO é demonstrada aqui: sem chave real
 *   não há resposta de provedor. Isso depende das chaves do usuário no
 *   aparelho dele.
 * - Duas fases (fase1/fase2): a instrumentação roda NO MESMO processo
 *   do app, então `pm clear` e `am force-stop` de dentro do teste
 *   matam o próprio teste (foi uma das causas do crash do run
 *   Demonstracao #1). Quem limpa o estado e mata o processo entre as
 *   fases é o workflow, de fora: pm clear antes da fase1 e
 *   force-stop entre fase1 e fase2. Assim a persistência é provada
 *   com morte real do processo, sem suicídio da instrumentação.
 * - A tela de Configurações usa FLAG_SECURE (proteção real contra
 *   captura). O screenshot 06a registra esse bloqueio como ele é. Para
 *   os demais screenshots de Configurações, este teste limpa a flag
 *   apenas na janela do emulador de demonstração — o app em uso normal
 *   continua protegido. Nenhum código de produção foi alterado.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DemoNeviInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)

    private val shotDir: File =
        File(context.getExternalFilesDir(null), "demo-screenshots").apply { mkdirs() }
    private fun log(step: String) {
        // Append: fase1 e fase2 rodam em processos separados (o workflow
        // mata o processo entre elas) e compartilham o mesmo demo-log.txt.
        File(shotDir, "demo-log.txt").appendText(step + "\n")
    }

    private fun shot(name: String) {
        closeNotificationShadeIfOpen()
        device.waitForIdle(2_000)
        Thread.sleep(600)
        val file = File(shotDir, "$name.png")
        val ok = device.takeScreenshot(file)
        log("screenshot $name.png ok=$ok bytes=${if (file.exists()) file.length() else -1}")
    }

    private fun waitText(text: String, timeoutMs: Long = 8_000): Boolean =
        device.wait(Until.hasObject(By.textContains(text)), timeoutMs)

    private fun waitDesc(desc: String, timeoutMs: Long = 8_000): Boolean =
        device.wait(Until.hasObject(By.descContains(desc)), timeoutMs)

    /**
     * Fecha a cortina de notificacoes se ela estiver aberta (run #5: o
     * swipe de busca do UiScrollable partia da borda superior e abriu a
     * shade — Internet/Bluetooth/Do Not Disturb — escondendo o app; o
     * screenshot 10 registrou a cortina e "Mostrar chave" nao foi
     * encontrado). Com a shade aberta o pacote em primeiro plano e o
     * SystemUI, nao o app; pressBack fecha so a cortina, sem navegar
     * no app.
     */
    private fun closeNotificationShadeIfOpen() {
        ensureAppForeground()
    }

    /**
     * Garante o app em primeiro plano SEM pressBack em loop (run #6: o
     * app saiu para o launcher e o detector antigo tratava qualquer
     * pacote != app como cortina, apertando Back dezenas de vezes no
     * launcher sem relancar nada, queimando 380s).
     * - App em primeiro plano: nada a fazer.
     * - SystemUI (cortina de notificacoes de verdade): pressBack no
     *   maximo 2 vezes, conferindo apos cada uma.
     * - Launcher/qualquer outro pacote: relanca o app pelo launch
     *   intent SEM CLEAR_TASK (traz a tarefa existente de volta, se
     *   ela ainda existir) e espera o pacote voltar, com limite.
     */
    private fun ensureAppForeground() {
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
        log("app fora de primeiro plano (pacote=${device.currentPackageName}); relancando pelo launch intent")
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) context.startActivity(intent)
        val voltou = device.wait(
            Until.hasObject(By.pkg(context.packageName).depth(0)), 10_000
        )
        device.waitForIdle(1_500)
        log("relancamento: app em primeiro plano=$voltou pacote=${device.currentPackageName}")
    }

    /**
     * Swipe vertical SEGURO: comeca e termina sempre entre 30% e 80% da
     * altura da tela, nunca na borda superior (que abre a cortina de
     * notificacoes) nem na inferior (gesto de home). Nenhum gesto da
     * demonstracao pode partir das bordas.
     */
    private fun safeVerticalSwipe(fromFraction: Double, toFraction: Double) {
        val w = device.displayWidth
        val h = device.displayHeight
        val fromY = (h * fromFraction.coerceIn(0.30, 0.80)).toInt()
        val toY = (h * toFraction.coerceIn(0.30, 0.80)).toInt()
        device.swipe(w / 2, fromY, w / 2, toY, 18)
        device.waitForIdle(1_000)
        Thread.sleep(350)
        closeNotificationShadeIfOpen()
    }

    private fun textVisible(text: String): Boolean =
        device.findObjects(By.textContains(text)).any { visibleCenter(it) }

    /**
     * Rola ate o texto ficar visivel SEM UiScrollable.scrollIntoView:
     * aquele metodo busca nos dois sentidos com swipes proprios que
     * partem da borda superior ao procurar para cima, abrindo a
     * cortina de notificacoes (run #5). Aqui a busca e manual, so com
     * swipes seguros no meio da tela: primeiro para baixo no conteudo
     * (dedo sobe, revela o que esta abaixo), depois para cima no
     * conteudo (dedo desce a partir de 38% da altura, revela o topo).
     */
    private fun scrollToText(text: String) {
        closeNotificationShadeIfOpen()
        if (textVisible(text)) return
        repeat(4) {
            safeVerticalSwipe(0.72, 0.38)
            if (textVisible(text)) return
        }
        repeat(8) {
            safeVerticalSwipe(0.38, 0.72)
            if (textVisible(text)) return
        }
        device.waitForIdle(1_000)
    }

    private fun visibleCenter(obj: UiObject2): Boolean {
        val b = obj.visibleBounds
        return b.width() > 0 && b.height() > 0 &&
            b.centerY() in 0..device.displayHeight &&
            b.centerX() in 0..device.displayWidth
    }


    private fun descVisible(desc: String): Boolean =
        device.findObjects(By.descContains(desc)).any { visibleCenter(it) }

    /**
     * Volta das Configuracoes ao chat de forma robusta (run #8: o teste
     * rolou ate "Aparencia" ficar visivel e procurou "Voltar", mas o
     * cabecalho com a seta fica ACIMA do cartao Aparencia na coluna
     * rolavel — Aparencia visivel nao garante Voltar na tela, e a
     * descricao nao foi encontrada). Agora: fecha o teclado, rola o
     * conteudo para baixo (dedo desce no meio da tela, revelando o
     * topo) ate a descricao "Voltar" estar visivel e clica nela; se
     * mesmo assim nao aparecer, um unico pressBack seguro (app em
     * primeiro plano, teclado fechado). Nos dois caminhos, confirma a
     * chegada ao chat pelo botao Enviar/campo de mensagem.
     */
    private fun backToChat(): Boolean {
        ensureAppForeground()
        hideKeyboard()
        repeat(10) {
            if (descVisible("Voltar")) {
                if (clickDesc("Voltar")) {
                    device.waitForIdle(1_500)
                    Thread.sleep(500)
                    return waitDesc("Enviar", 8_000) || waitText("Digite algo", 3_000)
                }
            }
            safeVerticalSwipe(0.38, 0.72)
        }
        log("Voltar nao apareceu apos rolar ao topo; pressBack unico seguro")
        ensureAppForeground()
        hideKeyboard()
        if (device.currentPackageName != context.packageName) return false
        device.pressBack()
        device.waitForIdle(1_500)
        Thread.sleep(500)
        ensureAppForeground()
        return waitDesc("Enviar", 8_000) || waitText("Digite algo", 3_000)
    }

    private fun clickText(text: String, scroll: Boolean = false): Boolean {
        closeNotificationShadeIfOpen()
        if (scroll) scrollToText(text)
        val candidates = device.findObjects(By.textContains(text))
            .filter { visibleCenter(it) }
        val target = candidates.firstOrNull { it.text == text } ?: candidates.firstOrNull()
        if (target == null) {
            log("AVISO: texto nao encontrado para clicar: $text")
            return false
        }
        target.click()
        device.waitForIdle(2_000)
        Thread.sleep(400)
        return true
    }

    private fun clickDesc(desc: String): Boolean {
        closeNotificationShadeIfOpen()
        if (!waitDesc(desc, 5_000)) {
            log("AVISO: descricao nao encontrada: $desc")
            return false
        }
        val target = device.findObjects(By.descContains(desc))
            .firstOrNull { visibleCenter(it) }
        if (target == null) {
            log("AVISO: descricao fora da tela: $desc")
            return false
        }
        target.click()
        device.waitForIdle(2_000)
        Thread.sleep(400)
        return true
    }


    /**
     * Fecha o teclado virtual (run Demonstracao #3: com o teclado aberto
     * apos o envio sem chave, o cabecalho Menu/Configuracoes sai da area
     * visivel e o UiAutomator nao encontra a descricao, embora ela exista
     * no codigo). pressBack com teclado aberto fecha so o teclado.
     */
    /** Teclado virtual comprovadamente visivel nesta janela? */
    private fun keyboardVisible(): Boolean {
        var visible = false
        try {
            instrumentation.runOnMainSync {
                val activity = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).firstOrNull()
                val insets = activity?.window?.decorView?.rootWindowInsets
                visible = insets?.isVisible(WindowInsets.Type.ime()) == true
            }
        } catch (e: Exception) {
            log("keyboardVisible nao verificavel: ${e.message}")
        }
        return visible
    }

    private fun hideKeyboard() {
        // Run #6: typeInField ja apertava Back e hideKeyboard apertava
        // de novo; o primeiro Back escondeu o teclado (logcat:
        // HIDE_SOFT_INPUT_BY_BACK_KEY) e o segundo FECHOU a tarefa do
        // app (transicao CLOSE -> launcher). Back so com o teclado
        // comprovadamente aberto, uma unica vez.
        if (!keyboardVisible()) {
            log("hideKeyboard: teclado ja fechado, sem pressBack")
            return
        }
        device.pressBack()
        device.waitForIdle(1_000)
        Thread.sleep(300)
        ensureAppForeground()
    }

    /**
     * Rola a tela para cima (conteudo sobe) para trazer elementos da
     * borda inferior para a area visivel. Run #4: o campo da chave ficou
     * na borda de baixo, o icone Ocultar e o botao Salvar Chave ficaram
     * abaixo da dobra e o UiAutomator nao os encontrou, embora as
     * descricoes/textos existam em SettingsScreen.kt.
     */
    private fun swipeUpContent() {
        // Mesmo gesto de antes, mas pelo caminho seguro (run #5): nunca
        // partir da borda superior, e fechar a cortina se ela abrir.
        safeVerticalSwipe(0.72, 0.38)
    }

    /**
     * A chave ficticia esta visivel em algum campo editavel na tela?
     * Le o texto dos campos diretamente em vez de buscar
     * By.textContains(chave): o UiAutomator registra o seletor no
     * logcat ("Searching for node with selector..."), o que fazia a
     * propria busca aparecer como vazamento no run #4.
     */
    private fun fictitiousKeyVisibleInField(): Boolean =
        device.findObjects(By.clazz("android.widget.EditText"))
            .filter { visibleCenter(it) }
            .any { (it.text ?: "").contains("DEMO_FICTICIA") }

    /** Campo editável mais próximo (abaixo) do rótulo informado. */
    private fun fieldNearLabel(label: String): UiObject2? {
        scrollToText(label)
        val labelObj = device.findObjects(By.textContains(label))
            .firstOrNull { visibleCenter(it) } ?: return null
        val editables = device.findObjects(By.clazz("android.widget.EditText"))
            .filter { visibleCenter(it) }
        return editables.minByOrNull {
            kotlin.math.abs(it.visibleBounds.centerY() - labelObj.visibleBounds.centerY())
        }
    }

    private fun typeInField(label: String, value: String): Boolean {
        val field = fieldNearLabel(label) ?: run {
            log("AVISO: campo nao encontrado perto de: $label")
            return false
        }
        field.click()
        device.waitForIdle(1_000)
        field.setText(value)
        device.waitForIdle(1_000)
        // Fecha o teclado sem sair da tela (so se ele estiver aberto).
        hideKeyboard()
        return true
    }

    private fun clickCheckboxFor(text: String): Boolean {
        scrollToText(text)
        val textObj = device.findObjects(By.textContains(text))
            .firstOrNull { visibleCenter(it) } ?: return false
        val boxes = device.findObjects(By.checkable(true))
            .filter { visibleCenter(it) }
        val box = boxes.minByOrNull {
            kotlin.math.abs(it.visibleBounds.centerY() - textObj.visibleBounds.centerY())
        } ?: return false
        if (!box.isChecked) box.click()
        device.waitForIdle(1_500)
        return true
    }

    /** Limpa FLAG_SECURE só nesta janela do emulador de demonstração. */
    private fun clearSecureFlagForDemo() {
        instrumentation.runOnMainSync {
            val activities = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
            activities.forEach {
                it.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        log("FLAG_SECURE limpa apenas no emulador de demonstracao para capturar Configuracoes")
        Thread.sleep(400)
    }

    private fun launchApp() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), 20_000)
        device.waitForIdle(3_000)
        Thread.sleep(1_500)
    }

    @Test
    fun fase1DemonstracaoCompleta() {
        log("DEMONSTRACAO NEVI - emulador GitHub Actions - app real, sem chave real")
        log("pacote=${context.packageName}")

        // Estado limpo é responsabilidade do workflow (pm clear de
        // fora, antes da instrumentação): de dentro, o pm clear mata
        // o processo do app = processo deste teste.
        launchApp()

        // 1) Abertura / tela principal
        assertTrue(
            "tela principal nao apareceu",
            waitText("Nevi está", 30_000) || waitText("Olá, eu sou o Nevi", 5_000)
        )
        shot("01-abertura-tela-principal")

        // 2) Drawer e nova conversa
        assertTrue(clickDesc("Menu"))
        assertTrue(waitText("Novo Chat"))
        shot("02-drawer-conversas")
        assertTrue(clickText("Novo Chat"))
        Thread.sleep(1_000)
        shot("03-nova-conversa")

        // 3) Envio sem chave configurada -> erro real exibido
        val field = device.findObjects(By.clazz("android.widget.EditText"))
            .firstOrNull { visibleCenter(it) }
        assertTrue("campo de mensagem nao encontrado", field != null)
        field!!.click()
        field.setText("Oi Nevi, voce esta ai?")
        device.waitForIdle(1_000)
        shot("04-mensagem-digitada")
        assertTrue(clickDesc("Enviar"))
        val semChave = waitText("esqueceu de me dar a chave", 30_000)
        log("erro sem chave exibido=$semChave")
        shot("05-erro-sem-chave")
        assertTrue("erro de sem chave nao exibido", semChave)

        // 4) Configurações (FLAG_SECURE real + captura da demonstração)
        // Teclado aberto empurra o cabecalho para fora da tela (run #3).
        hideKeyboard()
        assertTrue(clickDesc("Configurações"))
        assertTrue(waitText("Aparência"))
        shot("06a-configuracoes-flag-secure-bloqueio-real")
        clearSecureFlagForDemo()
        shot("06-configuracoes-aparencia")

        // Tema claro/escuro
        clickText("Claro")
        Thread.sleep(800)
        shot("07-tema-claro")
        clickText("Escuro")
        Thread.sleep(800)
        shot("08-tema-escuro")

        // 5) Provedores: visão geral
        scrollToText("Provedor ativo")
        shot("09-provedores-visao-geral")

        // 6) Groq: chave fictícia, máscara, mostrar/ocultar, salvar, testar, listar, modelo
        clickText("Groq", scroll = true)
        Thread.sleep(800)
        scrollToText("Chave de Groq")
        typeInField("Chave de Groq", "gsk_DEMO_FICTICIA_NAO_E_CHAVE_REAL")
        // Run #4: campo na borda inferior, icone de olho e Salvar Chave
        // abaixo da dobra. Fecha o teclado e rola ate o botao salvar
        // ficar visivel; assim campo inteiro e olho tambem ficam.
        hideKeyboard()
        scrollToText("Salvar Chave")
        swipeUpContent()
        scrollToText("Salvar Chave")
        shot("10-groq-chave-ficticia-mascarada")
        assertTrue("chave ficticia visivel mascarada", !fictitiousKeyVisibleInField())
        // Mostrar/ocultar sob controle: revela, confere pelo campo e
        // oculta de novo SEM fotografar a chave revelada.
        assertTrue("botao Mostrar chave nao encontrado", clickDesc("Mostrar chave"))
        Thread.sleep(500)
        val revelada = fictitiousKeyVisibleInField()
        log("mostrar chave revelou no campo (sem screenshot revelado)=$revelada")
        assertTrue("mostrar chave nao revelou", revelada)
        assertTrue("botao Ocultar chave nao encontrado", clickDesc("Ocultar chave"))
        Thread.sleep(500)
        val ocultaDeNovo = !fictitiousKeyVisibleInField()
        log("ocultar chave mascarou de novo=$ocultaDeNovo")
        assertTrue("ocultar chave nao mascarou de novo", ocultaDeNovo)
        shot("11-groq-chave-ficticia-mascarada-apos-mostrar-ocultar")
        assertTrue("botao Salvar Chave nao encontrado", clickText("Salvar Chave", scroll = true))
        val salvou = waitText("Chave salva criptografada", 20_000)
        log("chave ficticia salva=$salvou")
        shot("12-groq-chave-salva")
        assertTrue("salvar chave ficticia falhou", salvou)

        clickText("Testar chave na API", scroll = true)
        val recusada = waitText("recusada", 60_000)
        val semConexao = if (!recusada) waitText("erro na conexão", 5_000) else false
        val aceita = waitText("aceita pela API", 1_000)
        log("teste chave ficticia: recusada=$recusada semConexao=$semConexao aceita=$aceita")
        shot("13-groq-teste-chave-ficticia-erro-real")
        val vazouNaTela = fictitiousKeyVisibleInField()
        log("chave ficticia visivel na tela apos teste de conexao=$vazouNaTela")
        assertTrue("chave ficticia vazou na interface", !vazouNaTela)
        assertTrue("chave ficticia nao pode ser aceita", !aceita)
        assertTrue("erro real do teste de chave nao exibido", recusada || semConexao)

        // 6b) Mensagem que o app REALMENTE persiste: com a chave
        // ficticia salva, o envio insere a mensagem do usuario no banco
        // antes de chamar a API; a API recusa a chave (erro real) e a
        // mensagem fica na conversa. E esta mensagem que a fase2 procura
        // apos a morte do processo. (A mensagem do passo 3, sem nenhuma
        // chave, NAO e persistida por design: sendMessageLocked retorna
        // no erro de chave ausente antes de inserir — run #3 provou isso:
        // a fase2 nao a encontrou porque ela nunca foi salva.)
        assertTrue("nao conseguiu voltar ao chat (6b)", backToChat())
        val field2 = device.findObjects(By.clazz("android.widget.EditText"))
            .firstOrNull { visibleCenter(it) }
        assertTrue("campo de mensagem nao encontrado (6b)", field2 != null)
        field2!!.click()
        field2.setText("Mensagem de demonstracao persistida")
        device.waitForIdle(1_000)
        assertTrue(clickDesc("Enviar"))
        val recusadaChat = waitText("recusada", 60_000) ||
            waitText("erro na conexão", 5_000)
        val bolhaVisivel = waitText("Mensagem de demonstracao persistida", 10_000)
        log("mensagem persistida: bolha=$bolhaVisivel erroReal=$recusadaChat")
        shot("13b-mensagem-persistida-erro-real")
        assertTrue("mensagem enviada nao apareceu na conversa", bolhaVisivel)
        assertTrue("erro real da API nao exibido no chat", recusadaChat)
        hideKeyboard()
        assertTrue(clickDesc("Configurações"))
        assertTrue(waitText("Aparência"))
        clearSecureFlagForDemo()

        scrollToText("Listar modelos da Groq")
        clickText("Listar modelos da Groq", scroll = true)
        val listagemFalhou = waitText("Não consegui listar", 60_000) ||
            waitText("não retornou modelos", 5_000)
        log("listagem de modelos com chave ficticia falhou como esperado=$listagemFalhou")
        shot("14-groq-listagem-modelos-sem-chave-real")

        scrollToText("Modelo de Groq")
        clickText("openai/gpt-oss-120b", scroll = true)
        clickText("Salvar modelo", scroll = true)
        val modeloSalvo = waitText("Modelo de Groq salvo", 10_000)
        log("modelo Groq salvo=$modeloSalvo")
        assertTrue("modelo Groq nao salvou", modeloSalvo)
        shot("15-groq-modelo-selecionado")

        // 7) Demais provedores, um a um
        val outros = listOf(
            "Meta Model API" to "16-provedor-meta-model-api",
            "Cerebras" to "17-provedor-cerebras",
            "Together AI" to "18-provedor-together-ai",
            "Fireworks AI" to "19-provedor-fireworks-ai",
            "OpenRouter" to "20-provedor-openrouter"
        )
        for ((nome, foto) in outros) {
            scrollToText("Provedor ativo")
            clickText(nome, scroll = true)
            Thread.sleep(900)
            val editando = waitText("Modelo de $nome", 10_000)
            log("editando provedor $nome=$editando")
            assertTrue("nao abriu edicao de $nome", editando)
            shot(foto)
        }

        // 8) Meta: modelo conhecido manual + tornar ativo (persistência)
        scrollToText("Provedor ativo")
        clickText("Meta Model API", scroll = true)
        Thread.sleep(800)
        clickText("muse-spark-1.2", scroll = true)
        clickText("Salvar modelo", scroll = true)
        waitText("Modelo de Meta Model API salvo", 10_000)
        scrollToText("Usar este provedor")
        clickText("Usar este provedor", scroll = true)
        val metaAtiva = waitText("Meta Model API agora é o provedor ativo", 10_000)
        log("meta virou provedor ativo=$metaAtiva")
        assertTrue("Meta nao virou provedor ativo", metaAtiva)
        shot("21-meta-ativa-modelo-manual")

        // 9) Apagar a chave fictícia da Groq
        scrollToText("Provedor ativo")
        // Com a chave ficticia salva o chip vira "✓ Groq"; clicar no texto
        // exato "Groq" acertaria a linha do fallback, nao o chip.
        clickText("✓ Groq", scroll = true)
        Thread.sleep(800)
        clickText("Apagar chave de Groq", scroll = true)
        val apagou = waitText("Chave de Groq apagada", 20_000)
        log("chave ficticia apagada=$apagou")
        shot("22-groq-chave-apagada")
        assertTrue("apagar chave ficticia falhou", apagou)

        // 10) Fallback com consentimento
        scrollToText("Fallback entre provedores")
        shot("23-fallback-desligado-por-padrao")
        scrollToText("Fallback desligado")
        val switches = device.findObjects(By.checkable(true))
            .filter { visibleCenter(it) }
        // O primeiro checkable visível nesta área é o Switch do fallback.
        val switchFallback = switches.minByOrNull { it.visibleBounds.top }
        assertTrue("switch de fallback nao encontrado", switchFallback != null)
        if (!switchFallback!!.isChecked) switchFallback.click()
        device.waitForIdle(1_500)
        val ligou = waitText("Fallback ligado", 10_000)
        log("fallback ligado=$ligou")
        clickCheckboxFor("Groq (sem chave)")
        clickCheckboxFor("Cerebras (sem chave)")
        Thread.sleep(800)
        scrollToText("Fallback entre provedores")
        shot("24-fallback-ligado-autorizados")
        assertTrue("fallback nao ligou", ligou)

        // 11) Fim da fase1: voltar ao chat. O workflow mata o processo
        // (am force-stop de fora) e roda a fase2 num processo novo.
        assertTrue("nao conseguiu voltar ao chat no fim da fase1", backToChat())
        shot("25-chat-antes-de-fechar")
        device.pressHome()
        Thread.sleep(800)
        log("FIM DA FASE1 - workflow deve matar o processo e rodar a fase2")
    }

    @Test
    fun fase2VerificacaoPersistencia() {
        log("FASE2 - reabertura apos morte do processo (force-stop externo)")
        launchApp()
        // A conversa mais nova abre primeiro (ORDER BY timestamp DESC).
        val conversaPreservada =
            waitText("Mensagem de demonstracao persistida", 30_000)
        // Prova direta no banco, alem da tela: a mensagem enviada na
        // fase1 (com chave ficticia salva) existe apos a morte do processo.
        val persistidaNoBanco = runBlocking {
            val db = AppDatabase.getDatabase(context)
            val conversas = db.conversationDao().getAllConversations().first()
            conversas.any { conv ->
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
        val fallback = ProviderManager.getFallbackSettings(context)
        assertTrue("fallback nao persistiu ligado", fallback.enabled)
        assertTrue(
            "autorizados nao persistiram: ${fallback.allowedOrder}",
            fallback.allowedOrder.containsAll(listOf(ProviderId.GROQ, ProviderId.CEREBRAS))
        )
        runBlocking {
            assertNull(KeyManager.getApiKey(context, ProviderId.GROQ))
        }
        log("persistencia conferida: provedor=META modelo=muse-spark-1.2 fallback=${fallback.allowedOrder}")

        assertTrue(clickDesc("Configurações"))
        assertTrue(waitText("Aparência"))
        clearSecureFlagForDemo()
        scrollToText("Ativo agora")
        val ativoMeta = waitText("Ativo agora: Meta Model API", 10_000)
        log("configuracoes reabrem no provedor persistido=$ativoMeta")
        shot("27-persistencia-configuracoes")
        scrollToText("Fallback entre provedores")
        shot("28-persistencia-fallback")

        // Verificação de não-vazamento nos logs do aparelho.
        val logcat = try {
            device.executeShellCommand("logcat -d -t 2000")
        } catch (e: Exception) {
            log("logcat nao capturavel: ${e.message}")
            ""
        }
        // Run #4: o grep bruto do workflow achou a chave no logcat, mas
        // nenhuma linha com ela tinha tag do app (o log filtrado nao
        // tinha a chave nem a marca de redacao): era o framework de
        // teste registrando o proprio seletor de busca. A garantia que
        // importa e o APP nao logar a chave; linhas do UiAutomator/
        // TestRunner sao artefato da instrumentacao, nao do app. Qualquer
        // outra linha com a chave continua sendo vazamento e falha.
        val linhasComChave = logcat.lines().filter { it.contains("DEMO_FICTICIA") }
        val linhasDoAppOuSistema = linhasComChave.filterNot {
            it.contains(" UiDevice:") || it.contains(" UiObject2:") ||
                it.contains(" TestRunner:")
        }
        log("chave ficticia no logcat: total=${linhasComChave.size} foraDoFrameworkDeTeste=${linhasDoAppOuSistema.size} (linhas verificadas=${logcat.lines().size})")
        assertTrue("chave ficticia vazou no logcat fora do framework de teste", linhasDoAppOuSistema.isEmpty())

        log("FIM DA DEMONSTRACAO")
        log("Real: interface, navegacao, erro sem chave, cofre, selecao, fallback, persistencia.")
        log("Simulado/ficticio: a chave digitada. Erro do teste de chave e real, conexao com sucesso nao foi demonstrada.")
        log("Depende do aparelho/chaves do usuario: conversa com resposta, portugues, historico com provedor real.")
    }
}
