package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.CarteiraDeDinheiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Poupanca;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaEditarContaBancaria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para o Diagrama de Colaboração 'editarContaBancaria' (Seção 3.1.3).
 * Valida edição in-place, renomeação por identificador (RF3.3), conversão de tipo (RF3.3.1), guardas (RF3.4) e persistência SQLite.
 */
public class EditarContaBancariaTest {

	private PerfilDeUsuario perfil;
	private ControladorContaBancaria controlador;
	private TelaEditarContaBancaria tela;
	private Date dataInicial;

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
		perfil = new PerfilDeUsuario("Gabriel", "senha123");
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		Sessao.getInstancia().setPerfilAtivo(perfil);

		controlador = new ControladorContaBancaria(perfil);
		tela = new TelaEditarContaBancaria(controlador);
		dataInicial = new Date();

		ContaCorrente cc = ContaCorrente.criar("MinhaConta", "conta corrente", new BigDecimal("1000.00"), dataInicial, "Banco A", "0010", "00020");
		perfil.adicionarConta(cc);

		CarteiraDeDinheiro cd = CarteiraDeDinheiro.criar("MinhaCarteira", "carteira de dinheiro", new BigDecimal("50.00"), dataInicial);
		perfil.adicionarConta(cd);
	}

	@Test
	@DisplayName("Mensagens 1, 1.1 e 1.2: Deve obter e exibir dados atuais da conta para edição")
	public void testObterContaParaEdicao() {
		tela.editarContaBancaria("MinhaConta");

		ContaBancaria carregada = tela.getContaCarregada();
		assertNotNull(carregada, "A conta deve ser carregada na tela.");
		assertEquals("MinhaConta", carregada.getNomeDaContaBancaria());
		assertEquals(0, new BigDecimal("1000.00").compareTo(carregada.getSaldo()));
		assertInstanceOf(ContaCorrente.class, carregada);
	}

	@Test
	@DisplayName("Mensagens 2, 2.1, 2.2, 4 e 6: Deve atualizar Conta Corrente com sucesso in-place e persistir no SQLite (RF3.3, RN03, RN04)")
	public void testAtualizarContaCorrenteSucesso() {
		Date novaData = new Date();
		tela.preencherCamposParaEdicao("MinhaConta", "conta corrente", new BigDecimal("2500.00"), novaData, "Banco B", "0099", "00888");

		tela.editarContaBancaria();

		assertTrue(tela.isConfirmado(), "A tela deve confirmar a edição.");
		assertNull(tela.getMensagemErro());

		ContaBancaria contaAtualizada = perfil.buscarContaBancaria("MinhaConta");
		assertNotNull(contaAtualizada);
		assertEquals(0, new BigDecimal("2500.00").compareTo(contaAtualizada.getSaldo()));

		ContaCorrente cc = (ContaCorrente) contaAtualizada;
		assertEquals("Banco B", cc.getNomeDoBanco());
		assertEquals("0099", cc.getNumeroDaAgencia());
		assertEquals("00888", cc.getNumeroDaConta());

		// Verifica persistência no SQLite
		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		ContaCorrente doBanco = (ContaCorrente) Sessao.getInstancia().getPerfilAtivo().buscarContaBancaria("MinhaConta");
		assertNotNull(doBanco);
		assertEquals("Banco B", doBanco.getNomeDoBanco());
		assertEquals("0099", doBanco.getNumeroDaAgencia());
		assertEquals(0, new BigDecimal("2500.00").compareTo(doBanco.getSaldo()));
	}

	@Test
	@DisplayName("RF3.3 / RF4.7.1: Deve renomear conta mantendo o identificador único e permitir contas com mesmo nome e IDs distintos")
	public void testRenomearContaEPermitirNomesIguaisComIdentificadorDistinto() {
		ContaBancaria original = perfil.buscarContaBancaria("MinhaConta");
		int idOriginal = original.getIdentificador();
		assertTrue(idOriginal > 0);

		tela.editarContaBancaria("MinhaConta", idOriginal);
		tela.preencherCamposParaEdicao("ContaRenomeada", "conta corrente", new BigDecimal("1000.00"), dataInicial, "Banco A", "0010", "00020");
		tela.editarContaBancaria();

		assertTrue(tela.isConfirmado());
		ContaBancaria renomeada = perfil.buscarContaBancaria("ContaRenomeada", idOriginal);
		assertNotNull(renomeada);
		assertEquals(idOriginal, renomeada.getIdentificador());

		// Cadastra segunda conta com mesmo nome ("ContaRenomeada") e número diferente
		ContaCorrente segunda = ContaCorrente.criar("ContaRenomeada", "conta corrente", new BigDecimal("300.00"), dataInicial, "Banco C", "0002", "99999");
		perfil.adicionarConta(segunda);
		assertNotEquals(idOriginal, segunda.getIdentificador());
		assertEquals("Banco A", ((ContaCorrente) perfil.buscarContaBancaria("ContaRenomeada", idOriginal)).getNomeDoBanco());
		assertEquals("Banco C", ((ContaCorrente) perfil.buscarContaBancaria("ContaRenomeada", segunda.getIdentificador())).getNomeDoBanco());
	}

	@Test
	@DisplayName("Mensagens 3, 3.1, 3.2 e 6: Deve atualizar Carteira de Dinheiro com sucesso in-place (RF3.3, RN02, RN04)")
	public void testAtualizarCarteiraDeDinheiroSucesso() {
		Date novaData = new Date();
		tela.preencherCamposParaEdicao("MinhaCarteira", "carteira de dinheiro", new BigDecimal("120.00"), novaData);

		tela.editarContaBancaria();

		assertTrue(tela.isConfirmado());
		assertNull(tela.getMensagemErro());

		ContaBancaria contaAtualizada = perfil.buscarContaBancaria("MinhaCarteira");
		assertEquals(0, new BigDecimal("120.00").compareTo(contaAtualizada.getSaldo()));
	}

	@Test
	@DisplayName("Mensagens 3.1 e 5: Deve rejeitar atualização de carteira com saldo negativo (RN02)")
	public void testRejeitarAtualizacaoCarteiraSaldoNegativo() {
		Date novaData = new Date();
		tela.preencherCamposParaEdicao("MinhaCarteira", "carteira de dinheiro", new BigDecimal("-10.00"), novaData);

		tela.editarContaBancaria();

		assertFalse(tela.isConfirmado(), "Edição não deve ser confirmada para saldo negativo.");
		assertNotNull(tela.getMensagemErro(), "Deve exibir mensagem de erro.");

		ContaBancaria conta = perfil.buscarContaBancaria("MinhaCarteira");
		assertEquals(0, new BigDecimal("50.00").compareTo(conta.getSaldo()));
	}

	@Test
	@DisplayName("Mensagens 2.1 e 5: Deve rejeitar atualização de conta corrente com dados bancários inválidos (RN03)")
	public void testRejeitarAtualizacaoContaCorrenteDadosInvalidos() {
		tela.preencherCamposParaEdicao("MinhaConta", "conta corrente", new BigDecimal("2500.00"), new Date(), "", "", "");

		tela.editarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());

		ContaCorrente cc = (ContaCorrente) perfil.buscarContaBancaria("MinhaConta");
		assertEquals("Banco A", cc.getNomeDoBanco());
		assertEquals("0010", cc.getNumeroDaAgencia());
	}

	@Test
	@DisplayName("RF3.3.1: Deve converter ContaCorrente para CarteiraDeDinheiro e vice-versa quando não houver vínculos")
	public void testConversaoRealDeTipoSemVinculos() {
		tela.preencherCamposParaEdicao("MinhaConta", "carteira de dinheiro", new BigDecimal("1000.00"), dataInicial);
		tela.editarContaBancaria();

		assertTrue(tela.isConfirmado());
		assertInstanceOf(CarteiraDeDinheiro.class, perfil.buscarContaBancaria("MinhaConta"));

		tela.preencherCamposParaEdicao("MinhaCarteira", "poupanca", new BigDecimal("50.00"), dataInicial, "Caixa", "0123", "04567");
		tela.editarContaBancaria();

		assertTrue(tela.isConfirmado());
		ContaBancaria convertida = perfil.buscarContaBancaria("MinhaCarteira");
		assertInstanceOf(Poupanca.class, convertida);
		Poupanca poupanca = (Poupanca) convertida;
		assertEquals("Caixa", poupanca.getNomeDoBanco());
		assertEquals("0123", poupanca.getNumeroDaAgencia());
		assertEquals("04567", poupanca.getNumeroDaConta());
	}

	@Test
	@DisplayName("RF3.3.1: Deve bloquear troca de tipo para carteira quando houver cartões ou movimentações vinculadas")
	public void testBloquearTrocaDeTipoComVinculos() {
		ContaBancaria conta = perfil.buscarContaBancaria("MinhaConta");
		conta.setPossuiCartoesVinculados(true);

		tela.preencherCamposParaEdicao("MinhaConta", "carteira de dinheiro", new BigDecimal("1000.00"), dataInicial);
		tela.editarContaBancaria();

		assertFalse(tela.isConfirmado());
		assertNotNull(tela.getMensagemErro());
		assertInstanceOf(ContaCorrente.class, perfil.buscarContaBancaria("MinhaConta"));
	}

	@Test
	@DisplayName("RF3.4: Deve bloquear alteração de saldo inicial/data com movimentações ou período fechado, mas permitir alterar banco")
	public void testBloquearAlteracaoSaldoOuDataComMovimentacoesOuPeriodoFechado() {
		ContaBancaria conta = perfil.buscarContaBancaria("MinhaConta");
		conta.setPossuiMovimentacoes(true);

		tela.preencherCamposParaEdicao("MinhaConta", "conta corrente", new BigDecimal("9999.00"), dataInicial, "Banco B", "0010", "00020");
		tela.editarContaBancaria();
		assertFalse(tela.isConfirmado());
		assertEquals(0, new BigDecimal("1000.00").compareTo(perfil.buscarContaBancaria("MinhaConta").getSaldo()));

		conta.setPossuiMovimentacoes(false);
		conta.setPeriodoAberto(false);
		Date outroDia = new Date(dataInicial.getTime() - 86400000L);
		tela.preencherCamposParaEdicao("MinhaConta", "conta corrente", new BigDecimal("1000.00"), outroDia, "Banco B", "0010", "00020");
		tela.editarContaBancaria();
		assertFalse(tela.isConfirmado());

		tela.preencherCamposParaEdicao("MinhaConta", "conta corrente", new BigDecimal("1000.00"), dataInicial, "Banco B", "0077", "00088");
		tela.editarContaBancaria();
		assertTrue(tela.isConfirmado());
		assertEquals("Banco B", ((ContaCorrente) perfil.buscarContaBancaria("MinhaConta")).getNomeDoBanco());
	}

}
