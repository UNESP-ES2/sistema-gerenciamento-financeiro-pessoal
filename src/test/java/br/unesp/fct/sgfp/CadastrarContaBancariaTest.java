package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.CarteiraDeDinheiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Poupanca;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaCadastrarContaBancaria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para o Diagrama de Colaboração 'cadastrarContaBancaria' (Seção 3.1.3).
 * Valida os fluxos felizes e de exceção das modalidades polimórficas (RF3.1, RF3.1.1, RF3.1.2, RN02, RN03, RN04).
 */
public class CadastrarContaBancariaTest {

	private PerfilDeUsuario perfil;
	private ControladorContaBancaria controlador;
	private TelaCadastrarContaBancaria tela;

	@BeforeEach
	public void setUp() {
		perfil = new PerfilDeUsuario("Gabriel", "senha123");
		Sessao.getInstancia().autenticar("Gabriel", "senha123");

		controlador = new ControladorContaBancaria(perfil);
		tela = new TelaCadastrarContaBancaria(controlador);
	}

	@Test
	@DisplayName("Deve cadastrar Conta Corrente com sucesso (RF3.1, RN03, RN04)")
	public void testCadastrarContaCorrenteSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("ContaPrincipal", "conta corrente", 1500.0f, hoje, "Banco do Brasil", 1234, 56789);

		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar o cadastro da conta corrente.");
		assertNull(tela.getMensagemErro(), "Não deve haver mensagem de erro.");
		assertEquals(1, perfil.obterContas().size(), "O perfil deve conter exatamente 1 conta.");

		ContaBancaria conta = perfil.obterContas().get(0);
		assertInstanceOf(ContaCorrente.class, conta, "A conta deve ser uma instância de ContaCorrente.");
		assertEquals("ContaPrincipal", conta.getNomeDaContaBancaria());
		assertEquals("conta corrente", conta.getTipo());
		assertEquals(1500.0f, conta.getSaldo());
		assertEquals(hoje, conta.getDataDeReferencia());
		assertEquals("ativo", conta.getStatus());

		ContaCorrente cc = (ContaCorrente) conta;
		assertEquals("Banco do Brasil", cc.getNomeDoBanco());
		assertEquals(1234, cc.getNumeroDaAgencia());
		assertEquals(56789, cc.getNumeroDaConta());
	}

	@Test
	@DisplayName("Deve cadastrar Poupança com sucesso (RF3.1, RN03, RN04)")
	public void testCadastrarPoupancaSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("ReservaEmergencia", "poupanca", 3500.0f, hoje, "Caixa", 4321, 98765);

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
		assertEquals(4321, poupanca.getNumeroDaAgencia());
		assertEquals(98765, poupanca.getNumeroDaConta());
	}

	@Test
	@DisplayName("Deve cadastrar Carteira de Dinheiro com sucesso sem dados bancários (RF3.1, RN02, RN04)")
	public void testCadastrarCarteiraDeDinheiroSucesso() {
		Date hoje = new Date();
		tela.preencherCampos("CarteiraFisica", "carteira de dinheiro", 120.0f, hoje);

		tela.cadastrarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar o cadastro da carteira.");
		assertNull(tela.getMensagemErro());
		assertEquals(1, perfil.obterContas().size());

		ContaBancaria conta = perfil.obterContas().get(0);
		assertInstanceOf(CarteiraDeDinheiro.class, conta, "A conta deve ser uma instância de CarteiraDeDinheiro.");
		assertEquals("CarteiraFisica", conta.getNomeDaContaBancaria());
		assertEquals("carteira de dinheiro", conta.getTipo());
		assertEquals(120.0f, conta.getSaldo());
		assertEquals("ativo", conta.getStatus());
	}

	@Test
	@DisplayName("Deve rejeitar Carteira de Dinheiro com saldo inicial negativo (RN02)")
	public void testRejeitarCarteiraDeDinheiroSaldoNegativo() {
		Date hoje = new Date();
		tela.preencherCampos("CarteiraDevedora", "carteira de dinheiro", -50.0f, hoje);

		tela.cadastrarContaBancaria();

		assertFalse(tela.isConfirmado(), "Cadastro não deve ser confirmado para saldo negativo.");
		assertNotNull(tela.getMensagemErro(), "Deve exibir mensagem de erro.");
		assertEquals(0, perfil.obterContas().size(), "Nenhuma conta deve ser criada.");
	}

	@Test
	@DisplayName("Deve rejeitar Conta Corrente com campos bancários inválidos ou vazios (RN03)")
	public void testRejeitarContaBancariaCamposInvalidos() {
		Date hoje = new Date();
		tela.preencherCampos("ContaSemBanco", "conta corrente", 500.0f, hoje, "", 0, 123);

		tela.cadastrarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());
		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("Deve rejeitar conta sem nome ou sem data de referência (RN04)")
	public void testRejeitarContaSemNomeOuSemData() {
		tela.preencherCampos("", "conta corrente", 500.0f, null, "Banco", 123, 456);

		tela.cadastrarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());
		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("RF3.1.1: Deve rejeitar nome da conta curto, longo, com números ou especiais em Conta Corrente e Carteira")
	public void testValidacaoNomeIdentificacaoConta() {
		Date hoje = new Date();

		// Menos de 4 letras
		tela.preencherCampos("ABC", "conta corrente", 100.0f, hoje, "Itau", 123, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome de identificação"));

		// Mais de 18 letras
		tela.preencherCampos("NomeExtremamenteLongo", "conta corrente", 100.0f, hoje, "Itau", 123, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());

		// Com números
		tela.preencherCampos("Conta123", "conta corrente", 100.0f, hoje, "Itau", 123, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());

		// Com caracteres especiais/espaço na Carteira
		tela.preencherCampos("Carteira!", "carteira de dinheiro", 100.0f, hoje);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome de identificação"));

		assertEquals(0, perfil.obterContas().size());
	}

	@Test
	@DisplayName("RF3.1.2: Deve rejeitar nome do banco (<2 ou >40 chars), agência (>6 dígitos ou <=0) e conta (<=0)")
	public void testValidacaoCamposIdentificacaoBancaria() {
		Date hoje = new Date();

		// Banco curto (<2)
		tela.preencherCampos("ContaValida", "conta corrente", 100.0f, hoje, "A", 123, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome do banco"));

		// Banco longo (>40)
		tela.preencherCampos("ContaValida", "conta corrente", 100.0f, hoje, "BancoComNomeMuitoExtensoQueUltrapassaQuarenta", 123, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("nome do banco"));

		// Agência com mais de 6 dígitos
		tela.preencherCampos("ContaValida", "conta corrente", 100.0f, hoje, "Banco Inter", 1234567, 456);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("número da agência"));

		// Número da conta <= 0
		tela.preencherCampos("ContaValida", "conta corrente", 100.0f, hoje, "Banco Inter", 1234, 0);
		tela.cadastrarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertTrue(tela.getMensagemErro().contains("número da conta"));

		assertEquals(0, perfil.obterContas().size());
	}

}
