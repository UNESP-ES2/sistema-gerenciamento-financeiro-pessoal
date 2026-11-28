package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os diagramas 'Selecionar Previsao Pendente' e 'Confirmar Previsão' (Seção 3.1.4).
 */
public class ConfirmarLancamentoPrevistoTest {

	private ControladorLancamentoFinanceiro controlador;
	private RepositorioDeLancamentos repositorio;
	private TelaLancamentosFinanceiros tela;
	private ContaCorrente conta;
	private ContaCorrente contaInativa;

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
		conta = ContaCorrente.criar("ContaPrincipal", "conta corrente", new BigDecimal("1000.00"), dataRef, "Banco A", "0001", "11111");
		contaInativa = ContaCorrente.criar("ContaInativa", "conta corrente", new BigDecimal("500.00"), dataRef, "Banco B", "0002", "22222");
		contaInativa.setStatus("inativa");
		perfil.adicionarConta(conta);
		perfil.adicionarConta(contaInativa);

		repositorio = new RepositorioDeLancamentos();
		controlador = new ControladorLancamentoFinanceiro(repositorio);
		tela = new TelaLancamentosFinanceiros();
		controlador.setTelaLancamentosFinanceiros(tela);
	}

	@Test
	@DisplayName("RF4.20 / RF4.21: Deve confirmar previsão do mês corrente in-place aplicando efeito no saldo uma única vez")
	public void testConfirmarPrevisaoMesCorrente() {
		LocalDate hoje = LocalDate.now();
		Registro previsao = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("200.00"), "despesa", "previsto", hoje, YearMonth.from(hoje), null, "Internet", conta);
		assertEquals(0, new BigDecimal("1000.00").compareTo(conta.getSaldo()));

		controlador.selecionarPrevisaoPendente(previsao);
		assertEquals(previsao.getIdentificador(), tela.getLancamentoConfirmacao().getIdentificador());

		assertTrue(controlador.confirmarPrevisao(previsao.getIdentificador(), new BigDecimal("215.50"), hoje));
		assertTrue(tela.isAtualizada());
		assertEquals(0, new BigDecimal("784.50").compareTo(conta.getSaldo()));

		Registro atualizado = (Registro) repositorio.buscarPorId(previsao.getIdentificador(), List.of(conta));
		assertEquals("realizado", atualizado.getSituacao());
		assertEquals(0, new BigDecimal("215.50").compareTo(atualizado.getValor()));

		// Não pode confirmar novamente o mesmo registro já realizado
		assertFalse(controlador.confirmarPrevisao(previsao.getIdentificador(), new BigDecimal("215.50"), hoje));
		assertEquals(0, new BigDecimal("784.50").compareTo(conta.getSaldo()));
	}

	@Test
	@DisplayName("RF4.12 / RF4.20 / RN27: Confirmação de previsão histórica cria novo realizado vinculado, preserva original e bloqueia duplicidade")
	public void testConfirmarPrevisaoHistorica() {
		LocalDate mesPassado = LocalDate.now().minusMonths(1);
		Registro prevHistorica = new Registro(new BigDecimal("300.00"), "receita", "previsto",
				mesPassado, YearMonth.from(mesPassado), null, "Reembolso antigo", conta);
		repositorio.salvarRegistroComSaldo(prevHistorica, null);

		LocalDate hoje = LocalDate.now();
		assertTrue(controlador.confirmarPrevisao(prevHistorica.getIdentificador(), new BigDecimal("310.00"), hoje));
		assertEquals(0, new BigDecimal("1310.00").compareTo(conta.getSaldo()));

		// Previsão original deve permanecer intacta no SQLite (RN27)
		Registro originalPosConfirmacao = (Registro) repositorio.buscarPorId(prevHistorica.getIdentificador(), List.of(conta));
		assertEquals("previsto", originalPosConfirmacao.getSituacao());
		assertEquals(YearMonth.from(mesPassado), originalPosConfirmacao.getCompetencia());

		// Deve existir 1 novo registro realizado vinculado à previsão original
		List<LancamentoFinanceiro> todos = repositorio.listarTodos(List.of(conta));
		assertEquals(2, todos.size());
		LancamentoFinanceiro vinculado = todos.stream()
				.filter(l -> prevHistorica.getIdentificador() == (l.getIdPrevisaoOrigem() != null ? l.getIdPrevisaoOrigem() : -1))
				.findFirst()
				.orElse(null);
		assertNotNull(vinculado);
		assertEquals("realizado", vinculado.getSituacao());
		assertEquals(YearMonth.from(hoje), vinculado.getCompetencia());

		// Segunda tentativa de confirmar a mesma previsão histórica deve ser bloqueada (RN27)
		assertFalse(controlador.confirmarPrevisao(prevHistorica.getIdentificador(), new BigDecimal("310.00"), hoje));
		assertNotNull(tela.getMensagemErro());
		assertEquals(0, new BigDecimal("1310.00").compareTo(conta.getSaldo()));
	}

	@Test
	@DisplayName("Deve rejeitar confirmação com valor inválido, data futura ou conta inativa")
	public void testRejeitarConfirmacaoInvalida() {
		LocalDate hoje = LocalDate.now();
		Registro previsao = controlador.registrarLancamentoFinanceiro(
				new BigDecimal("100.00"), "despesa", "previsto", hoje, YearMonth.from(hoje), null, "Teste", conta);

		assertFalse(controlador.confirmarPrevisao(previsao.getIdentificador(), BigDecimal.ZERO, hoje));
		assertFalse(controlador.confirmarPrevisao(previsao.getIdentificador(), new BigDecimal("100.00"), hoje.plusDays(1)));

		conta.setStatus("inativa");
		assertFalse(controlador.confirmarPrevisao(previsao.getIdentificador(), new BigDecimal("100.00"), hoje));
		assertEquals(0, new BigDecimal("1000.00").compareTo(conta.getSaldo()));
	}

}
