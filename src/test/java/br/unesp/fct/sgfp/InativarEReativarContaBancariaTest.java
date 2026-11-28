package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaContasBancarias;
import br.unesp.fct.sgfp.view.TelaExibirContasBancarias;
import br.unesp.fct.sgfp.view.TelasContaBancaria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para os Diagramas de Colaboração 'inativarContaBancaria' e 'reativarContaBancaria' (Seção 3.1.3).
 * Valida a alternância de status entre 'inativa' e 'ativa', preservação de saldos (RN05) e persistência no SQLite.
 */
public class InativarEReativarContaBancariaTest {

	private PerfilDeUsuario perfil;
	private ControladorContaBancaria controlador;
	private TelasContaBancaria telaInativar;
	private TelaContasBancarias telaContasBancarias;
	private TelaExibirContasBancarias telaReativar;
	private ContaCorrente conta;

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
		telaInativar = new TelasContaBancaria(controlador);
		telaContasBancarias = new TelaContasBancarias(controlador);
		telaReativar = new TelaExibirContasBancarias(controlador);

		conta = ContaCorrente.criar("ContaInvestimento", "conta corrente", new BigDecimal("3000.00"), new Date(), "Banco X", "0123", "00456");
		perfil.adicionarConta(conta);
	}

	@Test
	@DisplayName("Mensagens 1 a 4 (inativarContaBancaria): Deve alterar status para 'inativa', preservar saldo e persistir no SQLite (RF3.6, RN05)")
	public void testInativarContaBancariaSucesso() {
		assertEquals("ativo", conta.getStatus(), "Status inicial deve ser ativo.");

		telaInativar.inativarContaBancaria("ContaInvestimento");

		ContaBancaria contaInativada = perfil.buscarContaBancaria("ContaInvestimento");
		assertNotNull(contaInativada);
		assertEquals("inativa", contaInativada.getStatus(), "Status deve ter sido alterado para 'inativa'.");
		assertEquals(0, new BigDecimal("3000.00").compareTo(contaInativada.getSaldo()), "RN05: O saldo da conta inativada deve ser rigorosamente preservado.");

		// Confirma persistência no SQLite
		Sessao.getInstancia().desconectar();
		Sessao.getInstancia().autenticar("Gabriel", "senha123");
		assertEquals("inativa", Sessao.getInstancia().getPerfilAtivo().buscarContaBancaria("ContaInvestimento").getStatus());
	}

	@Test
	@DisplayName("Validação nominal: Deve inativar conta utilizando a lifeline TelaContasBancarias")
	public void testInativarContaComTelaContasBancariasNominal() {
		telaContasBancarias.inativarContaBancaria("ContaInvestimento");

		ContaBancaria contaInativada = perfil.buscarContaBancaria("ContaInvestimento");
		assertEquals("inativa", contaInativada.getStatus());
	}

	@Test
	@DisplayName("Mensagens 1 a 4 (reativarContaBancaria): Deve alterar status para 'ativa', manter integridade e persistir no SQLite (RF3.7, RN05)")
	public void testReativarContaBancariaSucesso() {
		controlador.inativarContaBancaria("ContaInvestimento");
		assertEquals("inativa", conta.getStatus());

		telaReativar.reativarContaBancaria("ContaInvestimento");

		ContaBancaria contaReativada = perfil.buscarContaBancaria("ContaInvestimento");
		assertNotNull(contaReativada);
		assertEquals("ativa", contaReativada.getStatus(), "Status deve ter sido restaurado para 'ativa'.");
		assertEquals(0, new BigDecimal("3000.00").compareTo(contaReativada.getSaldo()), "RN05: O saldo da conta reativada deve permanecer intacto.");
	}

	@Test
	@DisplayName("Deve tratar busca de conta inexistente sem lançar exceções")
	public void testInativarEReativarContaInexistente() {
		assertDoesNotThrow(() -> {
			controlador.inativarContaBancaria("ContaQueNaoExiste");
			controlador.reativarContaBancaria("ContaQueNaoExiste");
		});
	}

}
