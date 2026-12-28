package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.Cartao;
import br.unesp.fct.sgfp.model.CompraEmCartao;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaRegistrarCompraEmCartao;
import br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiro;
import br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum;
import br.unesp.fct.sgfp.view.TelaRegistrarTransferenciaInterna;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os 4 diagramas de colaboração de 'Registrar lançamento financeiro' (Seção 3.1.4).
 */
public class RegistrarLancamentoFinanceiroTest {

	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;
	private TelaRegistrarLancamentoFinanceiro telaEscolha;
	private TelaRegistrarLancamentoFinanceiroComum telaComum;
	private TelaRegistrarTransferenciaInterna telaTransferencia;
	private TelaRegistrarCompraEmCartao telaCompraCartao;
	private ContaCorrente contaOrigem;
	private ContaCorrente contaDestino;
	private ContaCorrente contaInativa;
	private Cartao cartaoValido;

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

		Date dataRefPassada = Date.from(LocalDate.now().minusDays(60).atStartOfDay(ZoneId.systemDefault()).toInstant());
		contaOrigem = ContaCorrente.criar("ContaOrigem", "conta corrente", new BigDecimal("1000.00"), dataRefPassada, "Banco A", "0001", "11111");
		contaDestino = ContaCorrente.criar("ContaDestino", "conta corrente", new BigDecimal("500.00"), dataRefPassada, "Banco B", "0002", "22222");
		contaInativa = ContaCorrente.criar("ContaInativa", "conta corrente", new BigDecimal("200.00"), dataRefPassada, "Banco C", "0003", "33333");
		contaInativa.setStatus("inativa");

		perfil.adicionarConta(contaOrigem);
		perfil.adicionarConta(contaDestino);
		perfil.adicionarConta(contaInativa);

		cartaoValido = new Cartao(1, "NUBANK", "1234", contaOrigem, YearMonth.now().plusYears(1),
				new BigDecimal("1000.00"), 10, 20, true);

		repositorio = new RepositorioDeLancamentos();
		controlador = new ControladorLancamentoFinanceiro(repositorio);
		telaComum = new TelaRegistrarLancamentoFinanceiroComum(controlador);
		telaTransferencia = new TelaRegistrarTransferenciaInterna(controlador);
		telaCompraCartao = new TelaRegistrarCompraEmCartao(controlador);
		telaEscolha = new TelaRegistrarLancamentoFinanceiro(controlador);
	}

	@Test
	@DisplayName("Diagrama 1: Deve redirecionar conforme tipo de lançamento escolhido")
	public void testEscolherTipoLancamento() {
		telaEscolha.botaoEscolher("registro");
		assertTrue(telaComum.isExibida());

		telaEscolha.botaoEscolher("transferência interna");
		assertTrue(telaTransferencia.isExibida());

		telaEscolha.botaoEscolher("compra em cartão");
		assertTrue(telaCompraCartao.isExibida());
	}

	@Test
	@DisplayName("Diagrama 2: Deve registrar receita e despesa realizadas atualizando saldo BigDecimal e SQLite (RF4.1, RNF4.1)")
	public void testRegistrarReceitaEDespesaRealizadas() {
		LocalDate hoje = LocalDate.now();
		Registro receita = telaComum.botaoRegistrarLancamentoFinanceiro(
				new BigDecimal("250.55"), "receita", "realizado", hoje, YearMonth.from(hoje),
				LocalTime.of(10, 30), "Freela", contaOrigem);

		assertTrue(telaComum.isConfirmado());
		assertNotNull(receita);
		assertTrue(receita.getIdentificador() > 0);
		assertEquals(0, new BigDecimal("1250.55").compareTo(contaOrigem.getSaldo()));

		Registro despesa = telaComum.botaoRegistrarLancamentoFinanceiro(
				new BigDecimal("50.55"), "despesa", "realizado", hoje, YearMonth.from(hoje),
				null, "Mercado", contaOrigem);

		assertTrue(telaComum.isConfirmado());
		assertNotNull(despesa);
		assertEquals(0, new BigDecimal("1200.00").compareTo(contaOrigem.getSaldo()));
		assertTrue(repositorio.contaPossuiMovimentacoes(contaOrigem.getIdentificador()));
	}

	@Test
	@DisplayName("RN07: Lançamento previsto não deve alterar saldo bancário")
	public void testRegistrarLancamentoPrevistoNaoAlteraSaldo() {
		LocalDate futuro = LocalDate.now().plusDays(10);
		Registro previsto = telaComum.botaoRegistrarLancamentoFinanceiro(
				new BigDecimal("400.00"), "despesa", "previsto", futuro, YearMonth.from(futuro),
				null, "Aluguel", contaOrigem);

		assertTrue(telaComum.isConfirmado());
		assertNotNull(previsto);
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaOrigem.getSaldo()));
	}

	@Test
	@DisplayName("RF4.4: Deve rejeitar valor inválido, natureza inválida, conta inativa, data inválida e descrição > 150 chars")
	public void testValidacoesRegistroComum() {
		LocalDate hoje = LocalDate.now();

		// Valor zero ou > 2 casas decimais ou > 12 dígitos
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(BigDecimal.ZERO, "receita", "realizado", hoje, null, null, null, contaOrigem));
		assertFalse(telaComum.isConfirmado());
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.123"), "receita", "realizado", hoje, null, null, null, contaOrigem));
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("1000000000000.00"), "receita", "realizado", hoje, null, null, null, contaOrigem));

		// Natureza inválida
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "investimento", "realizado", hoje, null, null, null, contaOrigem));

		// Conta inativa (RF4.4.4, RN05)
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "despesa", "realizado", hoje, null, null, null, contaInativa));

		// Data realizada futura e mês anterior (RF4.4.2)
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "despesa", "realizado", hoje.plusDays(1), null, null, null, contaOrigem));
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "despesa", "realizado", hoje.minusMonths(1), null, null, null, contaOrigem));

		// Data prevista anterior à data de referência da conta
		ContaCorrente contaRefFutura = ContaCorrente.criar("ContaFutura", "conta corrente", BigDecimal.ZERO,
				Date.from(hoje.plusDays(15).atStartOfDay(ZoneId.systemDefault()).toInstant()), "Banco X", "0001", "99999");
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "receita", "previsto", hoje.plusDays(5), null, null, null, contaRefFutura));

		// Descrição > 150 caracteres (RN09)
		String descLonga = "a".repeat(151);
		assertNull(telaComum.botaoRegistrarLancamentoFinanceiro(new BigDecimal("10.00"), "receita", "realizado", hoje, null, null, descLonga, contaOrigem));

		assertEquals(0, new BigDecimal("1000.00").compareTo(contaOrigem.getSaldo()));
	}

	@Test
	@DisplayName("Diagrama 3: Deve registrar transferência interna atômica e validar contas distintas/ativas/datas (RF4.7, RF4.10, RF4.36)")
	public void testRegistrarTransferenciaInterna() {
		LocalDate hoje = LocalDate.now();
		TransferenciaInterna transf = telaTransferencia.botaoRegistrarTransferenciaInterna(
				new BigDecimal("300.00"), hoje, contaOrigem, contaDestino);

		assertTrue(telaTransferencia.isConfirmado());
		assertNotNull(transf);
		assertEquals(0, new BigDecimal("700.00").compareTo(contaOrigem.getSaldo()));
		assertEquals(0, new BigDecimal("800.00").compareTo(contaDestino.getSaldo()));

		// Mesma conta (RF4.10)
		assertNull(telaTransferencia.botaoRegistrarTransferenciaInterna(new BigDecimal("50.00"), hoje, contaOrigem, contaOrigem));
		assertFalse(telaTransferencia.isConfirmado());

		// Conta inativa (RF4.7.1)
		assertNull(telaTransferencia.botaoRegistrarTransferenciaInterna(new BigDecimal("50.00"), hoje, contaOrigem, contaInativa));

		// Data anterior à referência de uma das contas (RF4.10.1)
		ContaCorrente contaRecente = ContaCorrente.criar("ContaRecente", "conta corrente", BigDecimal.ZERO,
				Date.from(hoje.plusDays(5).atStartOfDay(ZoneId.systemDefault()).toInstant()), "Banco Y", "0001", "88888");
		assertNull(telaTransferencia.botaoRegistrarTransferenciaInterna(new BigDecimal("50.00"), hoje, contaOrigem, contaRecente));
	}

	@Test
	@DisplayName("Diagrama 4: Deve registrar compra em cartão com cálculo RN14, comprometimento de limite e validações (RF4.1.2, RF5.5, RF5.8)")
	public void testRegistrarCompraEmCartao() {
		LocalDate hoje = LocalDate.now();
		CompraEmCartao compra = telaCompraCartao.botaoRegistrarCompraEmCartao(
				cartaoValido, new BigDecimal("100.00"), hoje, 3, "Compra parcelada");

		assertTrue(telaCompraCartao.isConfirmado());
		assertNotNull(compra);
		assertEquals(3, compra.getParcelas().size());
		// RN14: 100.00 / 3 => 33.34 + 33.33 + 33.33
		assertEquals(0, new BigDecimal("33.34").compareTo(compra.getParcelas().get(0)));
		assertEquals(0, new BigDecimal("33.33").compareTo(compra.getParcelas().get(1)));
		assertEquals(0, new BigDecimal("33.33").compareTo(compra.getParcelas().get(2)));
		// Limite comprometido, conta bancária intacta (RN13, RN16)
		assertEquals(0, new BigDecimal("900.00").compareTo(cartaoValido.getLimiteDisponivel()));
		assertEquals(0, new BigDecimal("1000.00").compareTo(contaOrigem.getSaldo()));

		// Exceder limite disponível (RF5.5)
		assertNull(telaCompraCartao.botaoRegistrarCompraEmCartao(cartaoValido, new BigDecimal("950.00"), hoje, 1, "Estouro"));
		assertFalse(telaCompraCartao.isConfirmado());

		// Parcelas fora de 1..120 ou parcela < 0.01 (RF4.1.2)
		assertNull(telaCompraCartao.botaoRegistrarCompraEmCartao(cartaoValido, new BigDecimal("10.00"), hoje, 121, "Invalido"));
		assertNull(telaCompraCartao.botaoRegistrarCompraEmCartao(cartaoValido, new BigDecimal("0.02"), hoje, 3, "Menor que 1 centavo"));

		// Cartão vencido (RF5.8) ou inativo
		Cartao cartaoVencido = new Cartao(2, "VENCIDO", "9999", contaOrigem, YearMonth.now().minusMonths(1),
				new BigDecimal("500.00"), 10, 20, true);
		assertNull(telaCompraCartao.botaoRegistrarCompraEmCartao(cartaoVencido, new BigDecimal("20.00"), hoje, 1, "Vencido"));
	}

}
