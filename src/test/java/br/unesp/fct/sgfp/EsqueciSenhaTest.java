package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorPerfil;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.RepositorioDeCredenciais;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.InputEdicaoSenha;
import br.unesp.fct.sgfp.view.TelaAutenticacaoPerfil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes Modulares - Diagrama 5: Esqueci Senha Seguro (RF1.8 / RNF1.1 / CT-S1-008)")
public class EsqueciSenhaTest {

    private ControladorPerfil controlador;
    private Sessao sessao;
    private TelaAutenticacaoPerfil tela;
    private InputEdicaoSenha inputEdicaoSenha;

    @BeforeEach
    void setUp() {
        FabricaConexao.setUrlBanco("jdbc:sqlite:sgfp_teste.db");
        FabricaConexao.inicializarBanco();

        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM perfil");
            stmt.execute("DELETE FROM conta");
        } catch (Exception e) {
            fail("Falha ao inicializar base de dados: " + e.getMessage());
        }

        sessao = Sessao.getInstancia();
        sessao.desconectar();

        controlador = new ControladorPerfil(new RepositorioDeCredenciais(), sessao);
        inputEdicaoSenha = new InputEdicaoSenha();
        controlador.setInputEdicaoSenha(inputEdicaoSenha);

        tela = new TelaAutenticacaoPerfil(controlador);

        // Prepara usuário cadastrado com pergunta e resposta de segurança (RF1.8 / RNF1.1)
        controlador.cadastrarPerfil("Caroline", "senhaAntiga123", "Nome do primeiro pet?", "Bolinha");
        sessao.desconectar();
    }

    @Test
    @DisplayName("CT-S1-008: Senha e resposta de segurança devem ser armazenadas com hash PBKDF2 no SQLite")
    void testCredenciaisArmazenadasComHashNoSqlite() throws Exception {
        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT senha, resposta_seguranca FROM perfil WHERE nome = 'Caroline'")) {
            assertTrue(rs.next());
            String senhaArmazenada = rs.getString("senha");
            String respostaArmazenada = rs.getString("resposta_seguranca");

            assertTrue(senhaArmazenada.startsWith("pbkdf2$"), "Senha deve ser armazenada com hash PBKDF2");
            assertNotEquals("senhaAntiga123", senhaArmazenada);
            assertTrue(respostaArmazenada.startsWith("pbkdf2$"), "Resposta de segurança deve ser armazenada com hash PBKDF2");
            assertNotEquals("Bolinha", respostaArmazenada);
        }
    }

    @Test
    @DisplayName("CT-S1-008: Recuperação com resposta de segurança válida redefine senha SEM autenticar automaticamente")
    void testEsqueciSenhaSucessoPelaTela() {
        inputEdicaoSenha.setRespostaSeguranca("  bolinha  ");
        inputEdicaoSenha.setNovaSenha("novaSenhaForte123");
        inputEdicaoSenha.setConfirmacaoSenha("novaSenhaForte123");

        tela.preencherCampos("Caroline", "");
        tela.botaoEsqueceuSenha();

        assertEquals("Senha redefinida com sucesso! Faça login com a nova senha.", tela.getMensagem());
        assertFalse(sessao.isAutenticado(), "RNF1.1: Redefinição não deve abrir sessão autenticada automaticamente");

        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("Caroline", "novaSenhaForte123"));
        assertFalse(repo.verificarCredenciais("Caroline", "senhaAntiga123"));

        // Login posterior com a nova senha deve funcionar normalmente
        assertTrue(controlador.autenticarPerfil("Caroline", "novaSenhaForte123"));
        assertTrue(sessao.isAutenticado());
    }

    @Test
    @DisplayName("CT-S1-008: Resposta de segurança incorreta impede redefinição e não revela existência do usuário")
    void testEsqueciSenhaRespostaIncorreta() {
        inputEdicaoSenha.setRespostaSeguranca("RespostaErrada");
        inputEdicaoSenha.setNovaSenha("novaSenhaForte123");
        inputEdicaoSenha.setConfirmacaoSenha("novaSenhaForte123");

        tela.preencherCampos("Caroline", "");
        tela.botaoEsqueceuSenha();

        assertEquals("Não foi possível redefinir a senha. Verifique os dados informados.", tela.getMensagem());
        assertFalse(sessao.isAutenticado());

        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("Caroline", "senhaAntiga123"));
    }

    @Test
    @DisplayName("Nova senha inválida (curta ou confirmação divergente) dispara falhaDeEdicao()")
    void testEsqueciSenhaNovaSenhaInvalida() {
        inputEdicaoSenha.setRespostaSeguranca("Bolinha");
        inputEdicaoSenha.setNovaSenha("123");
        inputEdicaoSenha.setConfirmacaoSenha("123");

        tela.preencherCampos("Caroline", "");
        tela.botaoEsqueceuSenha();

        assertEquals("Falha na edição da senha: senha inválida ou confirmação divergente.", tela.getMensagem());
        assertFalse(sessao.isAutenticado());

        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("Caroline", "senhaAntiga123"));
    }

    @Test
    @DisplayName("CT-S1-008 / CUE UC-02: Usuário inexistente recebe mesma mensagem genérica sem revelar se o nome existe")
    void testEsqueciSenhaUsuarioInexistenteMensagemGenerica() {
        inputEdicaoSenha.setRespostaSeguranca("Bolinha");
        inputEdicaoSenha.setNovaSenha("novaSenhaForte123");
        inputEdicaoSenha.setConfirmacaoSenha("novaSenhaForte123");

        tela.preencherCampos("UsuarioInexistente", "");
        tela.botaoEsqueceuSenha();

        assertEquals("Não foi possível redefinir a senha. Verifique os dados informados.", tela.getMensagem());
        assertFalse(sessao.isAutenticado());
    }
}
