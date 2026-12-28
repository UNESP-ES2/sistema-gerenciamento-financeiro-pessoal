package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaEditarRegistro;
import br.unesp.fct.sgfp.view.TelaEditarTransferenciaInterna;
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
 * Testes unitários para os diagramas de 'Editar Lançamento Financeiro' (Seção 3.1.4).
 */
public class EditarLancamentoFinanceiroTest {

	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;
	private TelaEditarRegistro telaEditarRegistro;
	private TelaEditarTransferenciaInterna telaEditarTransferencia;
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
		telaEditarRegistro = new TelaEditarRegistro(controlador);
		telaEditarTransferencia = new TelaEditarTransferenciaInterna(controlador);
	}

	@Test
	@DisplayName("Deve editar registro no mês corrente revertendo efeito antigo e aplicando o novo sem duplicação (RF4.6, RF4.31)")
	public void testEditarRegistroMesCorrente() {
		LocalDate hoje = LocalDate.now();
		Registro criado = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("200.00"), "despesa", "realizado", hoje, YearMonth.from(hoje), null, "Inicial", contaA);
		assertEquals(0, new BigDecimal("800.00").compareTo(contaA.getSaldo()));

		// Altera para receita de 150.00 na contaB
		boolean editou = telaEditarRegistro.botaoEditarLancamentoFinanceiro(
				criado.getIdentificador(), new BigDecimal("150.00"), "receita", "realizado",
				hoje, YearMonth.from(hoje), null, "Editado", contaB);

		assertTrue(editou);
		assertTrue(telaEditarRegistro.isConfirmado());
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaA.getSaldo()), "Efeito anterior na contaA deve ser revertido.");
		assertEquals(0, new BigDecimal("650.00").compareTo(contaB.getSaldo()), "Novo efeito deve ser aplicado na contaB.");
	}

	@Test
	@DisplayName("RF4.5 / RF4.5.2 / RN26: Deve bloquear edição de registro histórico ou cancelado")
	public void testBloquearEdicaoHistoricoOuCancelado() {
		LocalDate mesPassado = LocalDate.now().minusMonths(1);
		Registro historico = new Registro(new BigDecimal("100.00"), "despesa", "realizado",
				mesPassado, YearMonth.from(mesPassado), null, "Passado", contaA);
		repositorio.salvarRegistroComSaldo(historico, null);

		boolean editouHistorico = telaEditarRegistro.botaoEditarLancamentoFinanceiro(
				historico.getIdentificador(), new BigDecimal("50.00"), "despesa", "realizado",
				LocalDate.now(), YearMonth.now(), null, "Tentativa", contaA);
		assertFalse(editouHistorico);
		assertFalse(telaEditarRegistro.isConfirmado());

		Registro cancelado = new Registro(new BigDecimal("100.00"), "despesa", "cancelado",
				LocalDate.now(), YearMonth.now(), null, "Cancelado", contaA);
		repositorio.salvarRegistroComSaldo(cancelado, null);

		boolean editouCancelado = telaEditarRegistro.botaoEditarLancamentoFinanceiro(
				cancelado.getIdentificador(), new BigDecimal("80.00"), "despesa", "realizado",
				LocalDate.now(), YearMonth.now(), null, "Tentativa", contaA);
		assertFalse(editouCancelado);
	}

	@Test
	@DisplayName("RF4.11 / RF4.36: Deve editar transferência interna no mês corrente e bloquear transferência histórica")
	public void testEditarTransferenciaInterna() {
		LocalDate hoje = LocalDate.now();
		TransferenciaInterna transf = controlador.registrarTransferenciaInterna(
				new BigDecimal("300.00"), hoje, contaA, contaB);
		assertEquals(0, new BigDecimal("700.00").compareTo(contaA.getSaldo()));
		assertEquals(0, new BigDecimal("800.00").compareTo(contaB.getSaldo()));

		// Edita valor para 100.00 invertendo origem e destino
		boolean editou = telaEditarTransferencia.botaoEditarTransferenciaInterna(
				transf.getIdentificador(), new BigDecimal("100.00"), hoje, contaB, contaA);

		assertTrue(editou);
		assertTrue(telaEditarTransferencia.isConfirmado());
		assertEquals(0, new BigDecimal("1100.00").compareTo(contaA.getSaldo()));
		assertEquals(0, new BigDecimal("400.00").compareTo(contaB.getSaldo()));

		// Bloquear transferência de mês anterior
		LocalDate mesPassado = LocalDate.now().minusMonths(1);
		TransferenciaInterna hist = new TransferenciaInterna(new BigDecimal("50.00"), mesPassado, contaA, contaB);
		repositorio.salvarTransferenciaAtomica(hist);
		assertFalse(telaEditarTransferencia.botaoEditarTransferenciaInterna(
				hist.getIdentificador(), new BigDecimal("60.00"), hoje, contaA, contaB));
	}

}
