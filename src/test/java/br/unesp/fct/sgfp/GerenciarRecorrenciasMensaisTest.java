package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.controller.ControladorRecorrenciaMensal;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.RecorrenciaMensal;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.RepositorioDeRecorrencias;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaRecorrenciasMensais;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os 4 diagramas de colaboração de Gerenciamento de Recorrências Mensais (Seção 3.1.4).
 */
public class GerenciarRecorrenciasMensaisTest {

	private RepositorioDeRecorrencias repoRecorrencias;
	private RepositorioDeLancamentos repoLancamentos;
	private ControladorRecorrenciaMensal controladorRec;
	private ControladorLancamentoFinanceiro controladorLanc;
	private TelaRecorrenciasMensais tela;
	private ContaCorrente contaAtiva;
	private ContaCorrente contaInativa;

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
		contaAtiva = ContaCorrente.criar("ContaAtiva", "conta corrente", new BigDecimal("1500.00"), dataRefPassada, "Banco A", "0001", "11111");
		contaInativa = ContaCorrente.criar("ContaInativa", "conta corrente", new BigDecimal("300.00"), dataRefPassada, "Banco B", "0002", "22222");
		contaInativa.setStatus("inativa");

		perfil.adicionarConta(contaAtiva);
		perfil.adicionarConta(contaInativa);

		repoRecorrencias = new RepositorioDeRecorrencias();
		repoLancamentos = new RepositorioDeLancamentos();
		controladorRec = new ControladorRecorrenciaMensal(repoRecorrencias, repoLancamentos);
		controladorRec.setContasReferencia(List.of(contaAtiva, contaInativa));
		tela = new TelaRecorrenciasMensais(controladorRec);

		controladorLanc = new ControladorLancamentoFinanceiro(repoLancamentos);
		controladorLanc.setContasReferencia(List.of(contaAtiva, contaInativa));
		controladorLanc.setControladorRecorrencia(controladorRec);
	}

	@Test
	@DisplayName("Diagramas 15 e 16: Deve acessar e cadastrar recorrência mensal válida e rejeitar entradas inválidas (RF4.8, RF4.26, RF4.30)")
	public void testAcessarECadastrarRecorrenciaMensal() {
		LocalDate hoje = LocalDate.now();
		RecorrenciaMensal criada = tela.botaoCadastrarRecorrencia(
				"despesa", new BigDecimal("199.90"), contaAtiva, hoje, hoje.getDayOfMonth(), "Academia");

		assertTrue(tela.isConfirmado());
		assertNotNull(criada);
		assertTrue(criada.getIdentificador() > 0);
		assertEquals("ativa", criada.getStatus());

		// Previsão do mês corrente gerada como 'previsto' sem alterar saldo (RN07, RF4.30)
		Registro previsao = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				criada.getIdentificador(), YearMonth.from(hoje), List.of(contaAtiva));
		assertNotNull(previsao);
		assertEquals("previsto", previsao.getSituacao());
		assertEquals(0, new BigDecimal("199.90").compareTo(previsao.getValor()));
		assertEquals(0, new BigDecimal("1500.00").compareTo(contaAtiva.getSaldo()));

		// Listagem no Diagrama 15
		ArrayList<RecorrenciaMensal> listadas = tela.acessarGerenciamentoRecorrencias();
		assertEquals(1, listadas.size());
		assertEquals("Academia", tela.getRecorrenciasExibidas().get(0).getDescricao());

		// Validações de erro (RF4.8, RF4.26.1, RN02, RN05, RN09)
		assertNull(tela.botaoCadastrarRecorrencia("transferência interna", new BigDecimal("50.00"), contaAtiva, hoje, 10, "Invalida"));
		assertFalse(tela.isConfirmado());
		assertNull(tela.botaoCadastrarRecorrencia("receita", BigDecimal.ZERO, contaAtiva, hoje, 10, "Valor zero"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("10.123"), contaAtiva, hoje, 10, "3 casas"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("100.00"), contaInativa, hoje, 10, "Conta inativa"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("100.00"), contaAtiva, hoje.minusDays(1), 10, "Data passada"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("100.00"), contaAtiva, hoje, 0, "Dia 0"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("100.00"), contaAtiva, hoje, 32, "Dia 32"));
		assertNull(tela.botaoCadastrarRecorrencia("receita", new BigDecimal("100.00"), contaAtiva, hoje, 10, "a".repeat(151)));
	}

	@Test
	@DisplayName("RF4.26: Não deve gerar ocorrência retroativa quando dia de repetição no mês inicial for anterior à data inicial")
	public void testNaoGerarOcorrenciaRetroativa() {
		LocalDate base = LocalDate.now().plusMonths(1).withDayOfMonth(15);
		RecorrenciaMensal rec = controladorRec.cadastrarRecorrencia(
				"receita", new BigDecimal("500.00"), contaAtiva, base, 10, "Aluguel recebido", base);

		assertNotNull(rec);
		assertEquals(LocalDate.of(base.plusMonths(1).getYear(), base.plusMonths(1).getMonth(), 10),
				rec.calcularPrimeiraDataOcorrencia());
		// No mês da data inicial (dia 15, repetição dia 10), nenhuma previsão deve existir
		assertNull(repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.from(base), List.of(contaAtiva)));

		// Ao avançar para o próximo mês válido, a previsão é gerada corretamente
		ArrayList<Registro> geradas = controladorRec.gerarPrevisoesMesCorrente(base.plusMonths(1));
		assertEquals(1, geradas.size());
		assertEquals(LocalDate.of(base.plusMonths(1).getYear(), base.plusMonths(1).getMonth(), 10),
				geradas.get(0).getDataEvento());
	}

	@Test
	@DisplayName("RF4.23.1: Deve ajustar dias 29/30/31 em meses curtos preservando dia configurado original")
	public void testAjusteDiaEmMesesCurtosPreservaDiaOriginal() {
		assertEquals(LocalDate.of(2027, 2, 28), RecorrenciaMensal.calcularDataNoMes(YearMonth.of(2027, 2), 31));
		assertEquals(LocalDate.of(2028, 2, 29), RecorrenciaMensal.calcularDataNoMes(YearMonth.of(2028, 2), 31));
		assertEquals(LocalDate.of(2027, 4, 30), RecorrenciaMensal.calcularDataNoMes(YearMonth.of(2027, 4), 31));

		int anoFuturoNaoBissexto = LocalDate.now().getYear() + 1;
		while (Year.isLeap(anoFuturoNaoBissexto)) {
			anoFuturoNaoBissexto++;
		}
		int anoFuturoBissexto = LocalDate.now().getYear() + 1;
		while (!Year.isLeap(anoFuturoBissexto)) {
			anoFuturoBissexto++;
		}

		RecorrenciaMensal rec = tela.botaoCadastrarRecorrencia(
				"despesa", new BigDecimal("90.00"), contaAtiva, LocalDate.now(), 31, "Plano Celular");
		assertNotNull(rec);

		controladorRec.gerarPrevisoesMesCorrente(LocalDate.of(anoFuturoNaoBissexto, 2, 1));
		Registro prevFevComum = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.of(anoFuturoNaoBissexto, 2), List.of(contaAtiva));
		assertEquals(LocalDate.of(anoFuturoNaoBissexto, 2, 28), prevFevComum.getDataEvento());

		controladorRec.gerarPrevisoesMesCorrente(LocalDate.of(anoFuturoBissexto, 2, 1));
		Registro prevFevBissexto = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.of(anoFuturoBissexto, 2), List.of(contaAtiva));
		assertEquals(LocalDate.of(anoFuturoBissexto, 2, 29), prevFevBissexto.getDataEvento());

		controladorRec.gerarPrevisoesMesCorrente(LocalDate.of(anoFuturoNaoBissexto, 3, 1));
		Registro prevMarco = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.of(anoFuturoNaoBissexto, 3), List.of(contaAtiva));
		assertEquals(LocalDate.of(anoFuturoNaoBissexto, 3, 31), prevMarco.getDataEvento());
		assertEquals(31, rec.getDiaDeRepeticao());
	}

	@Test
	@DisplayName("RF4.9: Deve gerar no máximo 1 previsão por mês mesmo após confirmação tardia de previsão histórica")
	public void testIdempotenciaGeracaoComConfirmacaoTardiaHistorica() throws Exception {
		LocalDate hoje = LocalDate.now();
		LocalDate mesPassadoRef = hoje.minusMonths(1);
		RecorrenciaMensal rec = RecorrenciaMensal.criar(
				"despesa", new BigDecimal("120.00"), contaAtiva, mesPassadoRef, hoje.getDayOfMonth(), "Internet", repoRecorrencias);

		// Simula previsão gerada no mês anterior
		YearMonth ymPassado = YearMonth.from(mesPassadoRef);
		int idPrevisaoAntiga;
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(
					 "INSERT INTO lancamento (tipo_lancamento, valor, natureza, situacao, data_evento, competencia, descricao, conta_id, recorrencia_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
					 Statement.RETURN_GENERATED_KEYS)) {
			stmt.setString(1, "REGISTRO");
			stmt.setString(2, "120.00");
			stmt.setString(3, "despesa");
			stmt.setString(4, "previsto");
			stmt.setString(5, mesPassadoRef.toString());
			stmt.setString(6, ymPassado.toString());
			stmt.setString(7, "Internet");
			stmt.setInt(8, contaAtiva.getIdentificador());
			stmt.setInt(9, rec.getIdentificador());
			stmt.executeUpdate();
			try (var keys = stmt.getGeneratedKeys()) {
				assertTrue(keys.next());
				idPrevisaoAntiga = keys.getInt(1);
			}
		}

		// Confirma previsão histórica no mês corrente (cria realizado com previsao_origem_id e mesmo recorrencia_id)
		assertTrue(controladorLanc.confirmarPrevisao(idPrevisaoAntiga, new BigDecimal("120.00"), hoje));

		// Ainda assim, o mês corrente deve gerar sua própria previsão mensal exatamente 1 vez
		ArrayList<Registro> primeiraChamada = controladorRec.gerarPrevisoesMesCorrente(hoje);
		ArrayList<Registro> segundaChamada = controladorRec.gerarPrevisoesMesCorrente(hoje);

		assertEquals(1, primeiraChamada.size());
		assertEquals(0, segundaChamada.size());
		assertNotNull(repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.from(hoje), List.of(contaAtiva)));
	}

	@Test
	@DisplayName("Diagrama 17: Editar recorrência deve atualizar previsão pendente atual e futuras, preservando realizadas (RF4.13, RF4.25)")
	public void testEditarRecorrenciaPreservandoRealizadas() {
		LocalDate hoje = LocalDate.now();
		int diaInicial = hoje.getDayOfMonth();
		RecorrenciaMensal rec = tela.botaoCadastrarRecorrencia(
				"despesa", new BigDecimal("200.00"), contaAtiva, hoje, diaInicial, "Condominio");
		assertNotNull(rec);

		int novoDiaPendente = Math.min(Math.max(diaInicial, 28), hoje.lengthOfMonth());
		boolean editado = tela.botaoEditarRecorrencia(rec, new BigDecimal("250.00"), "Condominio Reajustado", novoDiaPendente);
		assertTrue(editado);
		assertTrue(tela.isConfirmado());

		Registro prevAtual = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.from(hoje), List.of(contaAtiva));
		assertEquals(0, new BigDecimal("250.00").compareTo(prevAtual.getValor()));
		assertEquals("Condominio Reajustado", prevAtual.getDescricao());
		assertEquals(YearMonth.from(hoje).atDay(novoDiaPendente), prevAtual.getDataEvento());

		// Confirma realização da previsão atual -> torna-se imutável por edição da recorrência (RF4.13)
		assertTrue(controladorLanc.confirmarPrevisao(prevAtual.getIdentificador(), new BigDecimal("250.00"), hoje));
		assertTrue(tela.botaoEditarRecorrencia(rec, new BigDecimal("310.00"), "Novo Valor Futuro", 15));

		Registro realizadoAtual = (Registro) repoLancamentos.buscarPorId(prevAtual.getIdentificador(), List.of(contaAtiva));
		assertEquals("realizado", realizadoAtual.getSituacao());
		assertEquals(0, new BigDecimal("250.00").compareTo(realizadoAtual.getValor()));

		// Próxima geração já usa o novo valor configurado
		ArrayList<Registro> futuras = controladorRec.gerarPrevisoesMesCorrente(hoje.plusMonths(1));
		assertEquals(1, futuras.size());
		assertEquals(0, new BigDecimal("310.00").compareTo(futuras.get(0).getValor()));
		assertEquals("Novo Valor Futuro", futuras.get(0).getDescricao());

		// Edição inválida rejeitada
		assertFalse(tela.botaoEditarRecorrencia(rec, new BigDecimal("-10.00"), "Invalido", 10));
		assertFalse(tela.isConfirmado());
	}

	@Test
	@DisplayName("Diagrama 18: Encerrar recorrência deve cancelar previsão pendente sem excluir dados e impedir futuras (RF4.14, RF4.24, RNF3.1)")
	public void testEncerrarRecorrenciaEPersistenciaPosReinicio() {
		LocalDate hoje = LocalDate.now();
		RecorrenciaMensal rec = tela.botaoCadastrarRecorrencia(
				"receita", new BigDecimal("800.00"), contaAtiva, hoje, hoje.getDayOfMonth(), "Bolsa Pesquisa");
		assertNotNull(rec);

		Registro prevAntes = repoLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				rec.getIdentificador(), YearMonth.from(hoje), List.of(contaAtiva));
		assertNotNull(prevAntes);

		boolean encerrada = tela.botaoEncerrarRecorrencia(rec);
		assertTrue(encerrada);
		assertTrue(tela.isConfirmado());
		assertEquals("encerrada", rec.getStatus());

		// Registro não foi apagado fisicamente; situação passou a 'cancelado' (RF4.14, RF4.5.1)
		LancamentoFinanceiro aposEncerramento = repoLancamentos.buscarPorId(prevAntes.getIdentificador(), List.of(contaAtiva));
		assertNotNull(aposEncerramento);
		assertEquals("cancelado", aposEncerramento.getSituacao());

		// Recorrência encerrada não gera meses futuros e não pode ser editada/reencerrada
		assertTrue(controladorRec.gerarPrevisoesMesCorrente(hoje.plusMonths(1)).isEmpty());
		assertFalse(tela.botaoEditarRecorrencia(rec, new BigDecimal("900.00"), "Tentativa", 10));
		assertFalse(tela.botaoEncerrarRecorrencia(rec));

		// Simula reinício da aplicação: recarrega do SQLite (RNF3.1)
		ControladorRecorrenciaMensal novoControlador = new ControladorRecorrenciaMensal();
		novoControlador.setContasReferencia(List.of(contaAtiva));
		ArrayList<RecorrenciaMensal> recarregadas = novoControlador.acessarGerenciamentoRecorrencias();
		assertEquals(1, recarregadas.size());
		assertEquals("encerrada", recarregadas.get(0).getStatus());
		assertEquals(0, new BigDecimal("800.00").compareTo(recarregadas.get(0).getValor()));
	}

}
