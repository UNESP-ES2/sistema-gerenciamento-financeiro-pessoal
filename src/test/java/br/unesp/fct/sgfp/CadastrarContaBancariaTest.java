package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.CarteiraDeDinheiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Poupanca;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaCadastrarContaBancaria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para o Diagrama de Colaboração 'cadastrarContaBancaria' (Seção 3.1.3).
 * Valida fluxos felizes, exceções, precisão BigDecimal (RNF4.1), zeros à esquerda (RF3.1.2) e persistência SQLite.
 */
public class CadastrarContaBancariaTest {

	private PerfilDeUsuario perfil;
	private ControladorContaBancaria controlador;
	private TelaCadastrarContaBancaria tela;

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
			fail("Falha ao limpar tabela conta: " + e.getMessage());
		}

		Sessao.getInstancia().desconectar();
		perfil = new PerfilDeUsuario("Gabriel", "senha123");
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		Sessao.getInstancia().setPerfilAtivo(perfil);

		controlador = new ControladorContaBancaria(perfil);
		tela = new TelaCadastrarContaBancaria(controlador);
	}

	@Test
	@DisplayName("Deve cadastrar Conta Corrente com sucesso, BigDecimal e persistência SQLite (RF3.1, RN03, RN04, RNF4.1)")
	public void testCadastrarContaCorrenteSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("ContaPrincipal", "conta corrente", new BigDecimal("1500.00"), hoje, "Banco do Brasil", "1234", "56789");

		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar o cadastro da conta corrente.");
		assertNull(tela.getMensagemErro(), "Não deve haver mensagem de erro.");
		assertEquals(1, perfil.obterContas().size(), "O perfil deve conter exatamente 1 conta.");

		ContaBancaria conta = perfil.obterContas().get(0);
		assertInstanceOf(ContaCorrente.class, conta, "A conta deve ser uma instância de ContaCorrente.");
		assertTrue(conta.getIdentificador() > 0, "Identificador gerado no SQLite deve ser positivo.");
		assertEquals("ContaPrincipal", conta.getNomeDaContaBancaria());
		assertEquals("conta corrente", conta.getTipo());
		assertEquals(0, new BigDecimal("1500.00").compareTo(conta.getSaldo()));
		assertEquals(hoje, conta.getDataDeReferencia());
		assertEquals("ativo", conta.getStatus());

		ContaCorrente cc = (ContaCorrente) conta;
		assertEquals("Banco do Brasil", cc.getNomeDoBanco());
		assertEquals("1234", cc.getNumeroDaAgencia());
		assertEquals("56789", cc.getNumeroDaConta());
	}

	@Test
	@DisplayName("RF3.1.2 / RN03 / RNF3.1: Deve preservar zeros à esquerda, até 12 dígitos e recarregar do SQLite após desconectar")
	public void testPreservarZerosEsquerdaEPersistenciaPosReabertura() {
		Date hoje = new Date();
		tela.preencherCampos("ContaZeros", "conta corrente", new BigDecimal("250.75"), hoje, "Caixa", "0001", "000123456789");

		tela.cadastrarContaBancaria();
		assertTrue(tela.isConfirmado());

		// Simula encerramento de sessão e nova autenticação
		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel", "senha123");

		PerfilDeUsuario perfilRecarregado = Sessao.getInstancia().getPerfilAtivo();
		assertEquals(1, perfilRecarregado.obterContas().size(), "Conta deve ser recarregada do SQLite após login.");
		ContaCorrente recarregada = (ContaCorrente) perfilRecarregado.obterContas().get(0);
		assertEquals("0001", recarregada.getNumeroDaAgencia(), "Zeros à esquerda da agência devem ser preservados.");
		assertEquals("000123456789", recarregada.getNumeroDaConta(), "Zeros à esquerda e 12 dígitos da conta devem ser preservados.");
		assertEquals(0, new BigDecimal("250.75").compareTo(recarregada.getSaldo()));
	}

	@Test
	@DisplayName("RNF4.1: Deve manter precisão exata BigDecimal em operações de saldo (sem erro de ponto flutuante)")
	public void testPrecisaoMonetariaBigDecimal() {
		ContaCorrente conta = ContaCorrente.criar("ContaPrecisao", "conta corrente", new BigDecimal("0.10"), new Date(), "Inter", "0001", "0002");
		conta.aumentarSaldo(new BigDecimal("0.20"));
		assertEquals(0, new BigDecimal("0.30").compareTo(conta.getSaldo()));

		conta.alterarSaldo(new BigDecimal("0.05"), "despesa");
		assertEquals(0, new BigDecimal("0.25").compareTo(conta.getSaldo()));

		conta.reverterEfeitos(new BigDecimal("0.05"), "despesa");
		assertEquals(0, new BigDecimal("0.30").compareTo(conta.getSaldo()));
	}

	@Test
	@DisplayName("Deve cadastrar Poupança com sucesso (RF3.1, RN03, RN04)")
	public void testCadastrarPoupancaSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("ReservaEmergencia", "poupanca", new BigDecimal("3500.00"), hoje, "Caixa", "4321", "98765");

		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar o cadastro da poupança.");
		assertNull(tela.getMensagemErro());
		assertEquals(1, perfil.obterContas().size());

		ContaBancaria conta = perfil.obterContas().get(0);
		assertInstanceOf(Poupanca.class, conta, "A conta deve ser uma instância de Poupanca.");
		assertEquals("ReservaEmergencia", conta.getNomeDaContaBancaria());
		assertEquals("ativo", conta.getStatus());

		Poupanca poupanca = (Poupanca) conta;
		assertEquals("Caixa", poupanca.getNomeDoBanco());
		assertEquals("4321", poupanca.getNumeroDaAgencia());
		assertEquals("98765", poupanca.getNumeroDaConta());
	}

	@Test
	@DisplayName("Deve cadastrar Carteira de Dinheiro com sucesso sem dados bancários (RF3.1, RN02, RN04)")
	public void testCadastrarCarteiraDeDinheiroSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("CarteiraFisica", "carteira de dinheiro", new BigDecimal("120.00"), hoje);

		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar o cadastro da carteira.");
		assertNull(tela.getMensagemErro());
		assertEquals(1, perfil.obterContas().size());

		ContaBancaria conta = perfil.obterContas().get(0);
		assertInstanceOf(CarteiraDeDinheiro.class, conta, "A conta deve ser uma instância de CarteiraDeDinheiro.");
		assertEquals("CarteiraFisica", conta.getNomeDaContaBancaria());
		assertEquals("carteira de dinheiro", conta.getTipo());
		assertEquals(0, new BigDecimal("120.00").compareTo(conta.getSaldo()));
		assertEquals("ativo", conta.getStatus());
	}

	@Test
	@DisplayName("RN04 / CT-S1-020: Deve aceitar Carteira de Dinheiro com saldo inicial zero e negativo")
	public void testAceitarCarteiraDeDinheiroSaldoZeroENegativo() {
		Date hoje = new Date();
		tela.preencherCampos("CarteiraZero", "carteira de dinheiro", BigDecimal.ZERO, hoje);
		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "Cadastro deve ser confirmado para saldo inicial zero.");
		assertNull(tela.getMensagemErro());

		tela.preencherCampos("CarteiraDevedora", "carteira de dinheiro", new BigDecimal("-10.25"), hoje);
		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "Cadastro deve ser confirmado para saldo inicial negativo conforme RN04.");
		assertNull(tela.getMensagemErro());
		assertEquals(2, perfil.obterContas().size());
		assertEquals(0, new BigDecimal("-10.25").compareTo(perfil.buscarContaBancaria("CarteiraDevedora").getSaldo()));
	}

	@Test
	@DisplayName("Deve rejeitar Conta Corrente com campos bancários inválidos ou vazios (RN03)")
	public void testRejeitarContaBancariaCamposInvalidos() {
		Date hoje = new Date();
		tela.preencherCampos("ContaSemBanco", "conta corrente", new BigDecimal("500.00"), hoje, "", "", "123");

		tela.cadastrarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());
		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("Deve rejeitar conta sem nome ou sem data de referência (RN04)")
	public void testRejeitarContaSemNomeOuSemData() {
		tela.preencherCampos("", "conta corrente", new BigDecimal("500.00"), null, "Banco", "123", "456");

		tela.cadastrarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());
		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("RF3.1.1: Deve rejeitar nome da conta curto, longo, com números ou especiais em Conta Corrente e Carteira")
	public void testValidacaoNomeIdentificacaoConta() {
		Date hoje = new Date();

		tela.preencherCampos("ABC", "conta corrente", new BigDecimal("100.00"), hoje, "Itau", "123", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome de identificação"));

		tela.preencherCampos("NomeExtremamenteLongo", "conta corrente", new BigDecimal("100.00"), hoje, "Itau", "123", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());

		tela.preencherCampos("Conta123", "conta corrente", new BigDecimal("100.00"), hoje, "Itau", "123", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());

		tela.preencherCampos("Carteira!", "carteira de dinheiro", new BigDecimal("100.00"), hoje);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome de identificação"));

		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("RF3.1.2: Deve rejeitar nome do banco (<2 ou >40 chars), agência (>6 dígitos ou letras) e conta (>12 dígitos ou vazia)")
	public void testValidacaoCamposIdentificacaoBancaria() {
		Date hoje = new Date();

		tela.preencherCampos("ContaValida", "conta corrente", new BigDecimal("100.00"), hoje, "A", "123", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome do banco"));

		tela.preencherCampos("ContaValida", "conta corrente", new BigDecimal("100.00"), hoje, "BancoComNomeMuitoExtensoQueUltrapassaQuarenta", "123", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome do banco"));

		tela.preencherCampos("ContaValida", "conta corrente", new BigDecimal("100.00"), hoje, "Banco Inter", "1234567", "456");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("número da agência"));

		tela.preencherCampos("ContaValida", "conta corrente", new BigDecimal("100.00"), hoje, "Banco Inter", "1234", "1234567890123");
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("número da conta"));

		assertEquals(0, perfil.obterContas().size());
	}

}
