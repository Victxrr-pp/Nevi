package com.nevi.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nevi.app.data.AppDatabase
import com.nevi.app.data.ConversationEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proteção do título manual contra a geração automática, contra um
 * banco Room REAL (in-memory no emulador/aparelho): o UPDATE
 * condicional updateTitleIfAutomatic só grava em conversa ainda com
 * o título provisório e nunca renomeada manualmente.
 */
@RunWith(AndroidJUnit4::class)
class ConversationDaoTitleTest {

    private lateinit var db: AppDatabase

    @Before
    fun criaBancoRealEmMemoria() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun fechaBanco() {
        db.close()
    }

    private suspend fun tituloDe(id: Long): String =
        db.conversationDao().getAllConversations().first()
            .first { it.id == id }.title

    @Test
    fun tituloAutomaticoGravaEmConversaNormal() = runBlocking {
        val dao = db.conversationDao()
        val id = dao.insertConversation(
            ConversationEntity(title = NeviConfig.DEFAULT_CHAT_TITLE)
        )
        val linhas = dao.updateTitleIfAutomatic(
            id, "Ideias para a Nevi", NeviConfig.DEFAULT_CHAT_TITLE
        )
        assertEquals(1, linhas)
        assertEquals("Ideias para a Nevi", tituloDe(id))
    }

    @Test
    fun tituloManualNaoEhSobrescrito() = runBlocking {
        val dao = db.conversationDao()
        val id = dao.insertConversation(
            ConversationEntity(title = NeviConfig.DEFAULT_CHAT_TITLE)
        )
        // Renomeação manual real (marca titleManuallyRenamed = 1).
        dao.updateTitle(id, "Meu título escolhido")
        val linhas = dao.updateTitleIfAutomatic(
            id, "Título automático", NeviConfig.DEFAULT_CHAT_TITLE
        )
        assertEquals(0, linhas)
        assertEquals("Meu título escolhido", tituloDe(id))
    }

    @Test
    fun tituloManualAindaProvisorioNaoEhSobrescrito() = runBlocking {
        val dao = db.conversationDao()
        val id = dao.insertConversation(
            ConversationEntity(title = NeviConfig.DEFAULT_CHAT_TITLE)
        )
        // Usuário renomeou manualmente para o próprio texto provisório:
        // a flag protege mesmo com o título igual ao provisório.
        dao.updateTitle(id, NeviConfig.DEFAULT_CHAT_TITLE)
        val linhas = dao.updateTitleIfAutomatic(
            id, "Título automático", NeviConfig.DEFAULT_CHAT_TITLE
        )
        assertEquals(0, linhas)
        assertEquals(NeviConfig.DEFAULT_CHAT_TITLE, tituloDe(id))
    }

    @Test
    fun conversaAntigaComTituloExistenteNaoEhSobrescrita() = runBlocking {
        val dao = db.conversationDao()
        val id = dao.insertConversation(
            ConversationEntity(title = "Conversa antiga")
        )
        val linhas = dao.updateTitleIfAutomatic(
            id, "Título automático", NeviConfig.DEFAULT_CHAT_TITLE
        )
        assertEquals(0, linhas)
        assertEquals("Conversa antiga", tituloDe(id))
    }
}
