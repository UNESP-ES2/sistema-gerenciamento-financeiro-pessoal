package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorPerfil;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.RepositorioDeCredenciais;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaEditarPerfil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes Modulares - Diagrama 3: Editar Perfil (RF1.6)")
public class EditarPerfilTest {

    private ControladorPerfil controlador;
    private Sessao sessao;
    private TelaEditarPerfil tela;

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
        tela = new TelaEditarPerfil(controlador);

        // Pré-cadastra usuário e estabelece sessão ativa
        controlador.cadastrarPerfil("Gabriel", "senha123");
    }

    @Test
    @DisplayName("Mensagens 1 a 4: Edição de perfil com senha atual e novos dados válidos pela TelaEditarPerfil")
    void testEdicaoPerfilSucessoPelaTela() {
        tela.preencherCampos("senha123", "NovoGabriel", "novaSenha123", "novaSenha123");
        tela.botaoEditar();

        assertEquals("Perfil atualizado com sucesso!", tela.getMensagem());
        assertEquals("NovoGabriel", sessao.getPerfilAtivo().getNome(), "Perfil ativo na sessão deve refletir o novo nome");

        // Valida persistência das novas credenciais no SQLite
        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("NovoGabriel", "novaSenha123"), "Novas credenciais devem estar salvas no SQLite");
        assertFalse(repo.verificarCredenciais("Gabriel", "senha123"), "Credenciais antigas não devem mais ser válidas");
    }

    @Test
    @DisplayName("RF1.6: Deve permitir editar apenas o nome mantendo a senha atual")
    void testEdicaoApenasNome() {
        tela.preencherCampos("senha123", "CarolNunes", "", "");
        tela.botaoEditar();

        assertEquals("Perfil atualizado com sucesso!", tela.getMensagem());
        assertEquals("CarolNunes", sessao.getPerfilAtivo().getNome());

        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("CarolNunes", "senha123"), "Senha atual deve ser preservada");
    }

    @Test
    @DisplayName("RF1.6: Deve permitir editar apenas a senha mantendo o nome atual")
    void testEdicaoApenasSenha() {
        tela.preencherCampos("senha123", "", "novaSenha99", "novaSenha99");
        tela.botaoEditar();

        assertEquals("Perfil atualizado com sucesso!", tela.getMensagem());
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome());

        RepositorioDeCredenciais repo = new RepositorioDeCredenciais();
        assertTrue(repo.verificarCredenciais("Gabriel", "novaSenha99"), "Nova senha deve ser salva para o mesmo nome");
    }

    @Test
    @DisplayName("RF1.6: Deve bloquear edição quando a senha atual estiver incorreta ou vazia")
    void testEdicaoBloqueadaPorSenhaAtualIncorretaOuVazia() {
        tela.preencherCampos("", "NovoGabriel", "novaSenha123", "novaSenha123");
        tela.botaoEditar();
        assertEquals("Informe sua senha atual para confirmar as alterações.", tela.getMensagem());
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome());

        tela.preencherCampos("senhaErrada", "NovoGabriel", "novaSenha123", "novaSenha123");
        tela.botaoEditar();
        assertEquals("Senha atual incorreta.", tela.getMensagem());
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome());
    }

    @Test
    @DisplayName("Confirmação de senha divergente na TelaEditarPerfil bloqueia edição")
    void testEdicaoPerfilConfirmacaoDivergente() {
        tela.preencherCampos("senha123", "NovoGabriel", "novaSenha123", "senhaInvalida");
        tela.botaoEditar();

        assertEquals("A confirmação da nova senha não confere com a senha digitada.", tela.getMensagem());
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome(), "Dados da sessão não devem ser alterados");
    }

    @Test
    @DisplayName("Mensagens 2 e 4: Nome inválido (com números) bloqueia edição")
    void testEdicaoPerfilNomeInvalido() {
        tela.preencherCampos("senha123", "Gabriel123", "novaSenha123", "novaSenha123");
        tela.botaoEditar();

        assertEquals("O nome de usuário deve conter apenas letras, sem números ou símbolos.", tela.getMensagem());
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome());
    }

    @Test
    @DisplayName("Mensagens 2 e 4: Senha inválida (com espaços) bloqueia edição")
    void testEdicaoPerfilSenhaComEspacos() {
        tela.preencherCampos("senha123", "NovoGabriel", "senha com espaco", "senha com espaco");
        tela.botaoEditar();

        assertEquals("A nova senha não pode conter espaços.", tela.getMensagem());
    }

    @Test
    @DisplayName("DCD Sprint 2: ControladorPerfil.editarPerfil(nome, novaSenha, senhaAtual) deve validar senha atual e atualizar credenciais")
    void testControladorEditarPerfilTresParametros() {
        assertFalse(controlador.editarPerfil("NovoGabriel", "novaSenha123", "senhaErrada"));
        assertEquals("Gabriel", sessao.getPerfilAtivo().getNome());

        assertTrue(controlador.editarPerfil("NovoGabriel", "novaSenha123", "senha123"));
        assertEquals("NovoGabriel", sessao.getPerfilAtivo().getNome());
        assertTrue(new RepositorioDeCredenciais().verificarCredenciais("NovoGabriel", "novaSenha123"));
    }
}
