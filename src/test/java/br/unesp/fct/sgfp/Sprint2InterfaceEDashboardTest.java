package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.ResumoMensalDashboard;
import br.unesp.fct.sgfp.view.TelaEditarRegistro;
import br.unesp.fct.sgfp.view.TelaEditarTransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaExibirContasBancarias;
import br.unesp.fct.sgfp.view.TelaLancamentosFinanceiros;
import br.unesp.fct.sgfp.view.TelaRecorrenciasMensais;
import br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiro;
import br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum;
import br.unesp.fct.sgfp.view.TelaRegistrarTransferenciaInterna;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para indicadores consolidados do Dashboard, utilitários da UI e conformidade dos FXMLs da Sprint 2 (Módulo 3).
 */
public class Sprint2InterfaceEDashboardTest {

	private ContaCorrente contaAtiva;
	private ContaCorrente contaInativa;
	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;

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
		contaAtiva = ContaCorrente.criar("Principal", "conta corrente", new BigDecimal("1000.00"), dataRefPassada, "Banco A", "0001", "11111");
		contaInativa = ContaCorrente.criar("ReservaInativa", "conta corrente", new BigDecimal("500.00"), dataRefPassada, "Banco B", "0002", "22222");
		contaInativa.setStatus("inativa");

		perfil.adicionarConta(contaAtiva);
		perfil.adicionarConta(contaInativa);

		repositorio = new RepositorioDeLancamentos();
		controlador = new ControladorLancamentoFinanceiro(repositorio);
		controlador.setContasReferencia(List.of(contaAtiva, contaInativa));
	}

	@Test
	@DisplayName("RF2.1.2 / RF2.6 / RF4.5.1 / RN10 / RN11: Deve calcular e atualizar KPIs do Dashboard automaticamente sem contar cancelados ou transferências")
	public void testCalculoEAtualizacaoAutomaticaKpisDashboard() {
		LocalDate hoje = LocalDate.now();
		TelaExibirContasBancarias dashboard = new TelaExibirContasBancarias();

		// Registra receita realizada, despesa prevista e despesa realizada
		Registro recRealizada = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("400.00"), "receita", "realizado", hoje, YearMonth.from(hoje), null, "Freela", contaAtiva);
		Registro despPrevista = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("250.00"), "despesa", "previsto", hoje, YearMonth.from(hoje), null, "Internet", contaAtiva);
		controlador.registrarLancamentoFinanceiro(
				new BigDecimal("100.00"), "despesa", "realizado", hoje, YearMonth.from(hoje), null, "Mercado", contaAtiva);

		// Registra transferência para conta secundária ativa (não deve entrar em receita/despesa gerencial)
		ContaCorrente contaSecundaria = ContaCorrente.criar("Poupanca", "conta corrente", new BigDecimal("200.00"),
				contaAtiva.getDataDeReferencia(), "Banco C", "0003", "33333");
		Sessao.getInstancia().getPerfilAtivo().adicionarConta(contaSecundaria);
		controlador.setContasReferencia(List.of(contaAtiva, contaInativa, contaSecundaria));
		controlador.registrarTransferenciaInterna(new BigDecimal("150.00"), hoje, contaAtiva, contaSecundaria);

		// Simula um lançamento cancelado (RF4.5.1: não compõe saldo nem totais previstos)
		Registro cancelado = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("999.00"), "despesa", "previsto", hoje, YearMonth.from(hoje), null, "Cancelado", contaAtiva);
		repositorio.atualizarSituacaoRegistro(cancelado.getIdentificador(), "cancelado");

		ResumoMensalDashboard resumo1 = dashboard.calcularResumoMesCorrente();
		// Saldo total = (1000 + 400 - 100 - 150) + 500 (inativa) + (200 + 150) = 2000.00
		assertEquals(0, new BigDecimal("2000.00").compareTo(resumo1.getSaldoTotalContas()));
		assertEquals(0, new BigDecimal("400.00").compareTo(resumo1.getReceitasRealizadas()));
		assertEquals(0, new BigDecimal("0.00").compareTo(resumo1.getReceitasPrevistas()));
		assertEquals(0, new BigDecimal("100.00").compareTo(resumo1.getDespesasRealizadas()));
		assertEquals(0, new BigDecimal("250.00").compareTo(resumo1.getDespesasPrevistas()));
		assertEquals(0, new BigDecimal("150.00").compareTo(resumo1.getTotalTransferencias()));
		assertEquals(1, resumo1.getQuantidadeTransferencias());

		// Confirma a previsão e recalcula automaticamente (RF2.6)
		assertTrue(controlador.confirmarPrevisao(despPrevista.getIdentificador(), new BigDecimal("240.00"), hoje));
		ResumoMensalDashboard resumo2 = dashboard.calcularResumoMesCorrente();
		assertEquals(0, new BigDecimal("1760.00").compareTo(resumo2.getSaldoTotalContas()));
		assertEquals(0, new BigDecimal("340.00").compareTo(resumo2.getDespesasRealizadas()));
		assertEquals(0, new BigDecimal("0.00").compareTo(resumo2.getDespesasPrevistas()));

		// Exclui receita realizada e recalcula (RF2.6)
		assertTrue(controlador.excluirLancamentoFinanceiro(recRealizada.getIdentificador()));
		ResumoMensalDashboard resumo3 = dashboard.calcularResumoMesCorrente();
		assertEquals(0, new BigDecimal("1360.00").compareTo(resumo3.getSaldoTotalContas()));
		assertEquals(0, new BigDecimal("0.00").compareTo(resumo3.getReceitasRealizadas()));
	}

	@Test
	@DisplayName("RNF2.1 / RNF2.4 / RF4.7.1: Deve formatar moeda BRL, competência e conta com identificador único")
	public void testFormatadoresEParsingMonetario() {
		assertEquals(0, new BigDecimal("1234.56").compareTo(ResumoMensalDashboard.parseValorMonetario("R$ 1.234,56")));
		assertEquals(0, new BigDecimal("150.5").compareTo(ResumoMensalDashboard.parseValorMonetario("150,5")));
		assertNull(ResumoMensalDashboard.parseValorMonetario("abc"));
		assertNull(ResumoMensalDashboard.parseValorMonetario(""));

		String moeda = ResumoMensalDashboard.formatarMoeda(new BigDecimal("1234.50")).replace('\u00A0', ' ');
		assertTrue(moeda.contains("R$ 1.234,50"), "Formato obtido: " + moeda);
		assertEquals("Novembro/2026", ResumoMensalDashboard.formatarCompetencia(YearMonth.of(2026, 11)));

		String rotulo = ResumoMensalDashboard.formatarContaIdentificada(contaAtiva);
		assertTrue(rotulo.contains("#" + contaAtiva.getIdentificador()));
		assertTrue(rotulo.contains("Principal"));
	}

	@Test
	@DisplayName("Headless UI Safety: Todas as views da Sprint 2 devem inicializar e atualizar sem erros de Toolkit")
	public void testCompatibilidadeHeadlessViewsSprint2() {
		assertDoesNotThrow(() -> {
			new TelaExibirContasBancarias().atualizarTabelaEValores();
			new TelaRegistrarLancamentoFinanceiro(controlador).botaoEscolher("registro");
			new TelaRegistrarLancamentoFinanceiroComum(controlador).exibirMensagemErro("Teste erro");
			new TelaRegistrarTransferenciaInterna(controlador).exibirMensagemErro("Teste erro");
			new TelaEditarRegistro(controlador).exibirMensagemConfirmacao();
			new TelaEditarTransferenciaInterna(controlador).exibirMensagemConfirmacao();
			new TelaLancamentosFinanceiros(controlador).atualizarVisualizacao(contaAtiva);
			new TelaRecorrenciasMensais().exibirMensagemConfirmacao();
		});
	}

	@Test
	@DisplayName("RNF5: Arquivos FXML da Sprint 2 devem existir e não conter siglas técnicas RF/RN/RNF em textos visíveis")
	public void testFxmlsExistemESemSiglasTecnicasVisiveis() throws Exception {
		List<String> fxmls = List.of(
				"dashboard-view.fxml",
				"lancamentos-view.fxml",
				"recorrencias-view.fxml",
				"modal-escolher-lancamento.fxml",
				"modal-registrar-lancamento.fxml",
				"modal-registrar-transferencia.fxml",
				"modal-editar-registro.fxml",
				"modal-editar-transferencia.fxml"
		);

		Pattern attrVisivel = Pattern.compile("(?:text|promptText)\\s*=\\s*\"([^\"]*)\"");
		Pattern siglaTecnica = Pattern.compile("\\bRNF?\\d|\\bRN\\d", Pattern.CASE_INSENSITIVE);

		Path baseDir = Path.of("src/main/resources/br/unesp/fct/sgfp");
		for (String nome : fxmls) {
			Path arquivo = baseDir.resolve(nome);
			assertTrue(Files.exists(arquivo), "FXML ausente: " + arquivo);
			String conteudo = Files.readString(arquivo);
			Matcher m = attrVisivel.matcher(conteudo);
			while (m.find()) {
				String valorVisivel = m.group(1);
				assertFalse(siglaTecnica.matcher(valorVisivel).find(),
						"Sigla técnica encontrada em texto visível de " + nome + ": " + valorVisivel);
			}
		}
	}

}
