package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.CarteiraDeDinheiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Poupanca;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaExibirContasBancarias;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para o Diagrama de Colaboração 'selecionarContaBancaria' (Seção 3.1.2 - DCD Sprint 2).
 * Valida a seleção da conta bancária ativa via ControladorContaBancaria, atualização na Sessão e notificação Observer (RF3.5).
 */
public class SelecionarContaBancariaTest {

	private ContaCorrente cc;
	private Poupanca cp;
	private CarteiraDeDinheiro cd;
	private TelaExibirContasBancarias tela;

	@BeforeEach
	public void setUp() {
		FabricaConexao.setUrlBanco("jdbc:sqlite:sgfp_teste.db");
		FabricaConexao.inicializarBanco();
		try (Connection conn = FabricaConexao.getConexao();
			 Statement stmt = conn.createStatement()) {
			stmt.execute("DELETE FROM conta");
		} catch (Exception e) {
			fail("Falha ao limpar tabela conta: " + e.getMessage());
		}

		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel Ciriaco", "senha123");

		PerfilDeUsuario perfilAtivo = Sessao.getInstancia().getPerfilAtivo();
		cc = ContaCorrente.criar("InterPrincipal", "conta corrente", new BigDecimal("2500.00"), new Date(), "Inter", "0001", "1001");
		cp = Poupanca.criar("ReservaEmergencia", "poupanca", new BigDecimal("10000.00"), new Date(), "Nubank", "0001", "2002");
		cd = CarteiraDeDinheiro.criar("CarteiraFisica", "carteira de dinheiro", new BigDecimal("350.00"), new Date());

		perfilAtivo.adicionarConta(cc);
		perfilAtivo.adicionarConta(cp);
		perfilAtivo.adicionarConta(cd);

		tela = new TelaExibirContasBancarias();
	}

	@Test
	@DisplayName("Cenário 1: Mensagens 1, 1.1, 1.2 e 1.2.1: Deve selecionar conta ativa via TelaExibirContasBancarias e notificar via Observer")
	public void testSelecionarContaBancariaFluxoCompletoTela() {
		assertNull(Sessao.getInstancia().getContaAtiva(), "Inicialmente nenhuma conta deve estar ativa na sessão.");

		tela.setContaSelecionada(cc);
		tela.acaoSelecionarContaBancaria();

		ContaBancaria ativaNaSessao = Sessao.getInstancia().getContaAtiva();
		assertNotNull(ativaNaSessao, "A conta ativa na sessão não pode ser nula após a seleção.");
		assertEquals("InterPrincipal", ativaNaSessao.getNomeDaContaBancaria());
		assertEquals(0, new BigDecimal("2500.00").compareTo(ativaNaSessao.getSaldo()));

		ContaBancaria visualizada = tela.getContaVisualizada();
		assertNotNull(visualizada, "A tela deve ter sido notificada com a conta ativa atualizada.");
		assertEquals("InterPrincipal", visualizada.getNomeDaContaBancaria());
	}

	@Test
	@DisplayName("Cenário 2: Seleção polimórfica de diferentes modalidades de conta (Poupança e Carteira de Dinheiro)")
	public void testSelecionarContaPolimorfica() {
		tela.setContaSelecionada(cp);
		tela.acaoSelecionarContaBancaria();

		assertEquals("ReservaEmergencia", Sessao.getInstancia().getContaAtiva().getNomeDaContaBancaria());
		assertEquals("ReservaEmergencia", tela.getContaVisualizada().getNomeDaContaBancaria());
		assertInstanceOf(Poupanca.class, Sessao.getInstancia().getContaAtiva());

		tela.setContaSelecionada(cd);
		tela.acaoSelecionarContaBancaria();

		assertEquals("CarteiraFisica", Sessao.getInstancia().getContaAtiva().getNomeDaContaBancaria());
		assertEquals("CarteiraFisica", tela.getContaVisualizada().getNomeDaContaBancaria());
		assertInstanceOf(CarteiraDeDinheiro.class, Sessao.getInstancia().getContaAtiva());
	}

	@Test
	@DisplayName("Cenário 3: Seleção via ControladorContaBancaria garantindo atualização da Sessão e do Observer (DCD Sprint 2)")
	public void testSelecionarContaDiretoControlador() {
		ControladorContaBancaria ctrl = new ControladorContaBancaria();
		ctrl.selecionarContaBancaria(cp);

		assertNotNull(Sessao.getInstancia().getContaAtiva());
		assertEquals("ReservaEmergencia", Sessao.getInstancia().getContaAtiva().getNomeDaContaBancaria());
		assertEquals("ReservaEmergencia", tela.getContaVisualizada().getNomeDaContaBancaria());
	}

}
