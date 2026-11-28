package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.controller.ControladorRecorrenciaMensal;
import br.unesp.fct.sgfp.model.Cartao;
import br.unesp.fct.sgfp.model.CompraEmCartao;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.RepositorioDeRecorrencias;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaLancamentosFinanceiros;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os 4 diagramas de colaboração de Consulta de Lançamentos Financeiros (Seção 3.1.4).
 */
public class ConsultarLancamentoFinanceiroTest {

	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;
	private TelaLancamentosFinanceiros tela;
	private ContaCorrente contaOrigem;
	private ContaCorrente contaDestino;
	private Cartao cartaoA;
	private Cartao cartaoB;

	@BeforeEach
	public void setUp() {
		FabricaConexao.setUrlBanco("jdbc:sqlite:sgfp_teste.db");
		FabricaConexao.inicializarBanco();
		try (Connection conn = FabricaConexao.getConexao();
			 Statement stmt = conn.createStatement()) {
			stmt.execute("DELETE FROM lancamento");
			stmt.execute("DELETE FROM recorrencia");
			stmt.execute("DELETE FROM conta");
		} catch (Exception e) {
			fail("Falha ao limpar banco de testes: " + e.getMessage());
		}

		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		PerfilDeUsuario perfil = Sessao.getInstancia().getPerfilAtivo();

		Date dataRefPassada = Date.from(LocalDate.now().minusDays(60).atStartOfDay(ZoneId.systemDefault()).toInstant());
		contaOrigem = ContaCorrente.criar("ContaPrincipal", "conta corrente", new BigDecimal("2000.00"), dataRefPassada, "Banco A", "0001", "11111");
		contaDestino = ContaCorrente.criar("ContaReserva", "conta corrente", new BigDecimal("500.00"), dataRefPassada, "Banco B", "0002", "22222");
		perfil.adicionarConta(contaOrigem);
		perfil.adicionarConta(contaDestino);

		cartaoA = new Cartao(10, "CartaoA", "1234", contaOrigem, YearMonth.now().plusYears(1),
				new BigDecimal("3000.00"), 10, 20, true);
		cartaoB = new Cartao(20, "CartaoB", "5678", contaDestino, YearMonth.now().plusYears(1),
				new BigDecimal("1500.00"), 5, 15, true);

		repositorio = new RepositorioDeLancamentos();
		controlador = new ControladorLancamentoFinanceiro(repositorio);
		controlador.setContasReferencia(List.of(contaOrigem, contaDestino));
		controlador.setCartoesReferencia(List.of(cartaoA, cartaoB));
		tela = new TelaLancamentosFinanceiros(controlador);
	}

	@Test
	@DisplayName("Diagrama 11: Deve filtrar por natureza e competência, ordenar por data/id decrescente e não duplicar transferência (RF4.32, RF4.35.2, RN29)")
	public void testConsultarLancamentosComFiltrosEOrdenacao() throws Exception {
		LocalDate hoje = LocalDate.now();
		LocalDate dataRecente = hoje;
		LocalDate dataAnterior = hoje.getDayOfMonth() > 1 ? hoje.minusDays(1) : hoje;

		Registro receita = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("1000.00"), "receita", "realizado", dataAnterior,
				YearMonth.from(dataAnterior), LocalTime.of(9, 0), "Salario", contaOrigem);
		Registro despesa = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("250.00"), "despesa", "realizado", dataRecente,
				YearMonth.from(dataRecente), null, "Mercado", contaOrigem);
		TransferenciaInterna transf = controlador.registrarTransferenciaInterna(
				new BigDecimal("300.00"), dataRecente, contaOrigem, contaDestino);
		CompraEmCartao compra = controlador.registrarCompraEmCartao(
				cartaoA, new BigDecimal("150.00"), dataRecente, 2, "Compra Cartao A");

		assertNotNull(compra);

		// Visão consolidada "todos": receita + despesa + transferência única (sem compra em cartão)
		ArrayList<LancamentoFinanceiro> todos = tela.botaoListarLancamentosFinanceiros("todos", YearMonth.from(hoje).getMonthValue());
		assertEquals(3, todos.size());
		assertEquals(todos.size(), tela.getLancamentosExibidos().size());
		// Ordem decrescente por data_evento e id DESC em empate
		assertEquals(transf.getIdentificador(), todos.get(0).getIdentificador());
		assertEquals(despesa.getIdentificador(), todos.get(1).getIdentificador());
		assertEquals(receita.getIdentificador(), todos.get(2).getIdentificador());

		// Filtros individuais por natureza
		ArrayList<LancamentoFinanceiro> receitas = tela.botaoListarLancamentosFinanceiros("receita", YearMonth.now());
		assertEquals(1, receitas.size());
		assertEquals(receita.getIdentificador(), receitas.get(0).getIdentificador());

		ArrayList<LancamentoFinanceiro> despesas = tela.botaoListarLancamentosFinanceiros("despesa", YearMonth.now());
		assertEquals(1, despesas.size());
		assertEquals(despesa.getIdentificador(), despesas.get(0).getIdentificador());

		ArrayList<LancamentoFinanceiro> transferencias = tela.botaoListarLancamentosFinanceiros("transferência interna", YearMonth.now());
		assertEquals(1, transferencias.size());
		TransferenciaInterna tRetornada = (TransferenciaInterna) transferencias.get(0);
		assertEquals(contaOrigem.getIdentificador(), tRetornada.getContaOrigem().getIdentificador());
		assertEquals(contaDestino.getIdentificador(), tRetornada.getContaDestino().getIdentificador());

		// Consulta de mês histórico (RF4.38)
		YearMonth mesPassado = YearMonth.now().minusMonths(1);
		LocalDate dataPassada = mesPassado.atDay(10);
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(
					 "INSERT INTO lancamento (tipo_lancamento, valor, natureza, situacao, data_evento, competencia, descricao, conta_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
			stmt.setString(1, "REGISTRO");
			stmt.setString(2, "90.00");
			stmt.setString(3, "despesa");
			stmt.setString(4, "realizado");
			stmt.setString(5, dataPassada.toString());
			stmt.setString(6, mesPassado.toString());
			stmt.setString(7, "Conta antiga");
			stmt.setInt(8, contaOrigem.getIdentificador());
			stmt.executeUpdate();
		}

		ArrayList<LancamentoFinanceiro> historicos = tela.botaoListarLancamentosFinanceiros("todos", mesPassado);
		assertEquals(1, historicos.size());
		assertEquals("Conta antiga", historicos.get(0).getDescricao());
	}

	@Test
	@DisplayName("Diagrama 12: Deve listar movimentações da conta como origem ou destino distinguindo sinal do impacto (RF4.33)")
	public void testConsultarLancamentosDeContaSelecionada() {
		LocalDate hoje = LocalDate.now();
		Registro recOrigem = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("400.00"), "receita", "realizado", hoje, YearMonth.from(hoje), null, "Bonus", contaOrigem);
		Registro despDestino = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("50.00"), "despesa", "realizado", hoje, YearMonth.from(hoje), null, "Tarifa", contaDestino);
		TransferenciaInterna transf = controlador.registrarTransferenciaInterna(
				new BigDecimal("100.00"), hoje, contaOrigem, contaDestino);

		ArrayList<LancamentoFinanceiro> extratoOrigem = tela.botaoListarLancamentosFinanceiros(contaOrigem);
		assertEquals(2, extratoOrigem.size());
		assertEquals(transf.getIdentificador(), extratoOrigem.get(0).getIdentificador());
		assertEquals("-", controlador.obterSinalEfeitoNaConta(extratoOrigem.get(0), contaOrigem));
		assertEquals(recOrigem.getIdentificador(), extratoOrigem.get(1).getIdentificador());
		assertEquals("+", controlador.obterSinalEfeitoNaConta(extratoOrigem.get(1), contaOrigem));

		ArrayList<LancamentoFinanceiro> extratoDestino = tela.botaoListarLancamentosFinanceiros(contaDestino);
		assertEquals(2, extratoDestino.size());
		assertEquals("+", controlador.obterSinalEfeitoNaConta(extratoDestino.get(0), contaDestino));
		assertEquals(despDestino.getIdentificador(), extratoDestino.get(1).getIdentificador());
		assertEquals("-", controlador.obterSinalEfeitoNaConta(extratoDestino.get(1), contaDestino));
	}

	@Test
	@DisplayName("Diagrama 13: Deve recuperar e exibir detalhes de registro, transferência e compra em cartão (RF4.35, RF4.35.1, RF4.35.2)")
	public void testVisualizarDetalhesDeLancamentoFinanceiro() {
		LocalDate hoje = LocalDate.now();
		Registro reg = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("180.00"), "despesa", "realizado", hoje, YearMonth.from(hoje),
				LocalTime.of(14, 45), "Internet", contaOrigem);
		TransferenciaInterna transf = controlador.registrarTransferenciaInterna(
				new BigDecimal("220.00"), hoje, contaOrigem, contaDestino);
		CompraEmCartao compra = controlador.registrarCompraEmCartao(
				cartaoA, new BigDecimal("300.00"), hoje, 3, "Notebook");

		LancamentoFinanceiro detReg = tela.botaoVisualizarDetalhes(reg.getIdentificador());
		assertSame(detReg, tela.getLancamentoDetalhado());
		assertInstanceOf(Registro.class, detReg);
		assertEquals("Internet", detReg.getDescricao());
		assertEquals(LocalTime.of(14, 45), ((Registro) detReg).getHorario());
		assertEquals("ContaPrincipal", ((Registro) detReg).getConta().getNomeDaContaBancaria());

		LancamentoFinanceiro detTransf = tela.botaoVisualizarDetalhes(transf.getIdentificador());
		assertInstanceOf(TransferenciaInterna.class, detTransf);
		assertEquals("ContaPrincipal", ((TransferenciaInterna) detTransf).getContaOrigem().getNomeDaContaBancaria());
		assertEquals("ContaReserva", ((TransferenciaInterna) detTransf).getContaDestino().getNomeDaContaBancaria());

		LancamentoFinanceiro detCompra = tela.botaoVisualizarDetalhes(compra.getIdentificador());
		assertInstanceOf(CompraEmCartao.class, detCompra);
		CompraEmCartao compraDetalhada = (CompraEmCartao) detCompra;
		assertEquals("CartaoA", compraDetalhada.getCartao().getNome());
		assertEquals("1234", compraDetalhada.getCartao().getQuatroUltimosDigitos());
		assertEquals(3, compraDetalhada.getQuantidadeDeParcelas());

		assertNull(tela.botaoVisualizarDetalhes(999999));
		assertNotNull(tela.getMensagemErro());
	}

	@Test
	@DisplayName("Diagrama 14: Deve exibir apenas compras associadas ao cartão selecionado (RF4.34)")
	public void testExibirComprasDeCartaoSelecionado() {
		LocalDate hoje = LocalDate.now();
		CompraEmCartao c1 = controlador.registrarCompraEmCartao(cartaoA, new BigDecimal("120.00"), hoje, 2, "Farmacia");
		CompraEmCartao c2 = controlador.registrarCompraEmCartao(cartaoA, new BigDecimal("80.00"), hoje, 1, "Padaria");
		controlador.registrarCompraEmCartao(cartaoB, new BigDecimal("500.00"), hoje, 5, "Loja B");

		ArrayList<CompraEmCartao> comprasA = tela.botaoExibirLancamentosDoCartao(cartaoA.getIdentificador());
		assertEquals(2, comprasA.size());
		assertEquals(c2.getIdentificador(), comprasA.get(0).getIdentificador());
		assertEquals(c1.getIdentificador(), comprasA.get(1).getIdentificador());
		assertEquals(2, tela.getComprasCartaoExibidas().size());

		ArrayList<CompraEmCartao> comprasB = tela.botaoExibirLancamentosDoCartao(cartaoB.getIdentificador());
		assertEquals(1, comprasB.size());
		assertEquals("Loja B", comprasB.get(0).getDescricao());
	}

	@Test
	@DisplayName("RF4.9: Consulta ao mês corrente deve disparar geração idempotente de previsões recorrentes sem duplicação")
	public void testConsultaGeraPrevisaoRecorrenteSemDuplicar() {
		ControladorRecorrenciaMensal ctrlRec = new ControladorRecorrenciaMensal(new RepositorioDeRecorrencias(), repositorio);
		ctrlRec.setContasReferencia(List.of(contaOrigem, contaDestino));
		controlador.setControladorRecorrencia(ctrlRec);

		LocalDate hoje = LocalDate.now();
		ctrlRec.cadastrarRecorrencia("despesa", new BigDecimal("150.00"), contaOrigem, hoje, hoje.getDayOfMonth(), "Streaming");

		ArrayList<LancamentoFinanceiro> primeiraConsulta = tela.botaoListarLancamentosFinanceiros("despesa", YearMonth.now());
		ArrayList<LancamentoFinanceiro> segundaConsulta = tela.botaoListarLancamentosFinanceiros("despesa", YearMonth.now());

		assertEquals(1, primeiraConsulta.size());
		assertEquals(1, segundaConsulta.size());
		assertEquals("previsto", segundaConsulta.get(0).getSituacao());
		// Saldo da conta permanece inalterado (RN07, RF4.30)
		assertEquals(0, new BigDecimal("2000.00").compareTo(contaOrigem.getSaldo()));
	}

}
