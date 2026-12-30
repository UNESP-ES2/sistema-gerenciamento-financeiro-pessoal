package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaLancamentosFinanceiros;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os diagramas 'Selecionar Lançamento Financeiro' e 'Confirmar Exclusao' (Seção 3.1.4).
 */
public class ExcluirLancamentoFinanceiroTest {

	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;
	private TelaLancamentosFinanceiros tela;
	private ContaCorrente contaA;
	private ContaCorrente contaB;

	@BeforeEach
	public void setUp() {
		FabricaConexao.setUrlBanco("jdbc:sqlite:sgfp_teste.db");
		FabricaConexao.inicializarBanco();
		try (Connection conn = FabricaConexao.getConexao();
			 Statement stmt = conn.createStatement()) {
			stmt.execute("DELETE FROM lancamento");
			stmt.execute("DELETE FROM conta");
		} catch (Exception e) {
			fail("Falha ao limpar banco de testes: " + e.getMessage());
		}

		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();

		Date dataRef = Date.from(LocalDate.now().minusDays(60).atStartOfDay(ZoneId.systemDefault()).toInstant());
		contaA = ContaCorrente.criar("ContaAlfa", "conta corrente", new BigDecimal("1000.00"), dataRef, "Banco A", "0001", "11111");
		contaB = ContaCorrente.criar("ContaBeta", "conta corrente", new BigDecimal("500.00"), dataRef, "Banco B", "0002", "22222");
		perfil.adicionarConta(contaA);
		perfil.adicionarConta(contaB);

		repositorio = new RepositorioDeLancamentos();
		controlador = new ControladorLancamentoFinanceiro(repositorio);
		tela = new TelaLancamentosFinanceiros();
		controlador.setTelaLancamentosFinanceiros(tela);
	}

	@Test
	@DisplayName("RF4.15 / RF4.36: Deve selecionar e excluir registro realizado revertendo saldo, e excluir previsto sem alterar saldo")
	public void testSelecionarEExcluirRegistros() {
		LocalDate hoje = LocalDate.now();
		Registro realizado = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("250.00"), "despesa", "realizado", hoje, YearMonth.from(hoje), null, "Conta luz", contaA);
		assertEquals(0, new BigDecimal("750.00").compareTo(contaA.getSaldo()));

		controlador.selecionarLancamentoFinanceiro(realizado.getIdentificador());
		assertEquals(realizado.getIdentificador(), tela.getLancamentoConfirmacao().getIdentificador());

		assertTrue(controlador.excluirLancamentoFinanceiro(realizado.getIdentificador()));
		assertTrue(tela.isAtualizada());
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaA.getSaldo()));
		assertNull(repositorio.buscarPorId(realizado.getIdentificador(), null));

		// Previsto no mês corrente excluído não altera saldo
		LocalDate dataPrevistaMesCorrente = hoje.withDayOfMonth(Math.min(hoje.getDayOfMonth() + 1, hoje.lengthOfMonth()));
		Registro previsto = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("100.00"), "receita", "previsto", dataPrevistaMesCorrente, YearMonth.from(dataPrevistaMesCorrente), null, "Prev", contaA);
		assertTrue(controlador.excluirLancamentoFinanceiro(previsto.getIdentificador()));
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaA.getSaldo()));
	}

	@Test
	@DisplayName("RF4.36: Deve excluir transferência interna revertendo origem e destino atomicamente")
	public void testExcluirTransferenciaInterna() {
		TransferenciaInterna transf = controlador.registrarTransferenciaInterna(
				new BigDecimal("400.00"), LocalDate.now(), contaA, contaB);
		assertEquals(0, new BigDecimal("600.00").compareTo(contaA.getSaldo()));
		assertEquals(0, new BigDecimal("900.00").compareTo(contaB.getSaldo()));

		assertTrue(controlador.excluirLancamentoFinanceiro(transf.getIdentificador()));
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaA.getSaldo()));
		assertEquals(0, new BigDecimal("500.00").compareTo(contaB.getSaldo()));
		assertNull(repositorio.buscarPorId(transf.getIdentificador(), null));
	}

	@Test
	@DisplayName("RF4.15 / RF4.38: Deve bloquear exclusão de lançamento pertencente a mês anterior")
	public void testBloquearExclusaoMesAnterior() {
		LocalDate mesPassado = LocalDate.now().minusMonths(1);
		Registro historico = new Registro(new BigDecimal("100.00"), "despesa", "realizado",
				mesPassado, YearMonth.from(mesPassado), null, "Historico", contaA);
		repositorio.salvarRegistroComSaldo(historico, null);

		assertFalse(controlador.excluirLancamentoFinanceiro(historico.getIdentificador()));
		assertNotNull(tela.getMensagemErro());
		assertNotNull(repositorio.buscarPorId(historico.getIdentificador(), null));
	}

}
