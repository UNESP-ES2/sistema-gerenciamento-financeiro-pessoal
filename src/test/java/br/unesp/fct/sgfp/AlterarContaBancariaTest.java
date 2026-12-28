package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.model.CarteiraDeDinheiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Poupanca;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaConta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes unitários para o Diagrama de Colaboração 'alterarContaBancaria' (Seção 3.1.2).
 * Valida a listagem de contas bancárias do perfil para seleção e alteração da conta ativa (RF3.5).
 */
public class AlterarContaBancariaTest {

	private PerfilDeUsuario perfil;
	private ControladorContaBancaria controlador;
	private TelaConta telaConta;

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
		perfil = new PerfilDeUsuario("Gabriel Ciriaco", "senha123");
		Sessao.getInstancia().autenticar("Gabriel Ciriaco", "senha123");

		controlador = new ControladorContaBancaria(perfil);
		telaConta = new TelaConta(controlador);
	}

	@Test
	@DisplayName("Mensagens 1, 1.1, 1.2 e 1.3: Deve recuperar contas do perfil autenticado na Sessão e exibir na TelaConta")
	public void testAlterarContaBancariaComSucessoPerfilSessao() {
		PerfilDeUsuario perfilAtivo = Sessao.getInstancia().getPerfilAtivo();
		ContaCorrente cc = ContaCorrente.criar("InterPrincipal", "conta corrente", new BigDecimal("1500.00"), new Date(), "Inter", "0001", "12345");
		Poupanca cp = Poupanca.criar("ReservaEmergencia", "poupanca", new BigDecimal("5000.00"), new Date(), "Nubank", "0001", "67890");
		CarteiraDeDinheiro cd = CarteiraDeDinheiro.criar("CarteiraFisica", "carteira de dinheiro", new BigDecimal("200.00"), new Date());

		perfilAtivo.adicionarConta(cc);
		perfilAtivo.adicionarConta(cp);
		perfilAtivo.adicionarConta(cd);

		telaConta.acaoAlterarContaBancaria();

		ArrayList<ContaBancaria> contasExibidas = telaConta.getContasExibidas();
		assertNotNull(contasExibidas, "A lista de contas exibidas não pode ser nula.");
		assertEquals(3, contasExibidas.size(), "Devem ser exibidas exatamente 3 contas cadastradas.");
		assertEquals("InterPrincipal", contasExibidas.get(0).getNomeDaContaBancaria());
		assertEquals("ReservaEmergencia", contasExibidas.get(1).getNomeDaContaBancaria());
		assertEquals("CarteiraFisica", contasExibidas.get(2).getNomeDaContaBancaria());
	}

	@Test
	@DisplayName("Deve exibir lista vazia quando o perfil não possuir contas cadastradas")
	public void testAlterarContaBancariaPerfilSemContas() {
		telaConta.acaoAlterarContaBancaria();

		ArrayList<ContaBancaria> contasExibidas = telaConta.getContasExibidas();
		assertNotNull(contasExibidas, "A lista de contas exibidas não deve ser nula.");
		assertTrue(contasExibidas.isEmpty(), "A lista de contas deve estar vazia quando não há contas cadastradas.");
	}

	@Test
	@DisplayName("Deve permitir listagem de contas com perfil injetado diretamente no controlador")
	public void testAlterarContaBancariaComPerfilInjetado() {
		Sessao.getInstancia().desconectar();
		PerfilDeUsuario perfilIsolado = new PerfilDeUsuario("Caroline Nunes", "senha456");
		ContaCorrente cc = ContaCorrente.criar("BancoBrasil", "conta corrente", new BigDecimal("3000.00"), new Date(), "BB", "0100", "00200");
		perfilIsolado.adicionarConta(cc);

		ControladorContaBancaria ctrlIsolado = new ControladorContaBancaria(perfilIsolado);
		TelaConta telaIsolada = new TelaConta(ctrlIsolado);

		telaIsolada.acaoAlterarContaBancaria();

		ArrayList<ContaBancaria> contasExibidas = telaIsolada.getContasExibidas();
		assertNotNull(contasExibidas);
		assertEquals(1, contasExibidas.size());
		assertEquals("BancoBrasil", contasExibidas.get(0).getNomeDaContaBancaria());
	}

}
