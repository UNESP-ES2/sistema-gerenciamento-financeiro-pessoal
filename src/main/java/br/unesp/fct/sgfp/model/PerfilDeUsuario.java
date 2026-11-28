package br.unesp.fct.sgfp.model;

import java.util.ArrayList;

/**
 * Entidade de domínio PerfilDeUsuario gerada a partir do Astah (DCD).
 * Representa o titular da base financeira e agrega as contas bancárias (Especialista da Informação).
 */
public class PerfilDeUsuario {

	private String nome;
	private String senha;
	private ArrayList<ContaBancaria> contas = new ArrayList<>();

	public PerfilDeUsuario() {
	}

	public PerfilDeUsuario(String nome, String senha) {
		this.nome = nome;
		this.senha = senha;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getSenha() {
		return senha;
	}

	public void setSenha(String senha) {
		this.senha = senha;
	}

	public ArrayList<ContaBancaria> obterContas() {
		return contas;
	}

	public ContaBancaria buscarContaBancaria(String nomeDaContaBancaria) {
		if (nomeDaContaBancaria == null) return null;
		for (ContaBancaria c : contas) {
			if (nomeDaContaBancaria.equalsIgnoreCase(c.getNomeDaContaBancaria())) {
				return c;
			}
		}
		return null;
	}

	public void buscarContaBancaria() {
		// Sobrecarga sem argumentos prevista no DCD
	}

	/**
	 * Atualiza os atributos da conta bancária existente in-place ou converte a subclasse quando o tipo mudar (RF3.3, RF3.3.1, RF3.4).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, Float saldo, java.util.Date dataDeReferencia,
			String nomeDoBanco, int numeroDaAgencia, int numeroDaConta) {
		int indice = buscarIndiceContaBancaria(nomeDaContaBancaria);
		if (indice < 0) {
			return;
		}
		ContaBancaria conta = contas.get(indice);
		boolean ehPoupanca = tipo != null && (tipo.equalsIgnoreCase("poupanca") || tipo.equalsIgnoreCase("poupança"));
		boolean ehCorrente = tipo != null && tipo.equalsIgnoreCase("conta corrente");

		if (ehCorrente && conta instanceof ContaCorrente cc) {
			cc.setTipo(tipo);
			cc.setSaldo(saldo);
			cc.setDataDeReferencia(dataDeReferencia);
			cc.setNomeDoBanco(nomeDoBanco);
			cc.setNumeroDaAgencia(numeroDaAgencia);
			cc.setNumeroDaConta(numeroDaConta);
		} else if (ehPoupanca && conta instanceof Poupanca p) {
			p.setTipo(tipo);
			p.setSaldo(saldo);
			p.setDataDeReferencia(dataDeReferencia);
			p.setNomeDoBanco(nomeDoBanco);
			p.setNumeroDaAgencia(numeroDaAgencia);
			p.setNumeroDaConta(numeroDaConta);
		} else if (ehCorrente || ehPoupanca) {
			ContaBancaria nova = criarConta(conta.getNomeDaContaBancaria(), tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
			if (nova != null) {
				copiarMetadadosConta(conta, nova);
				contas.set(indice, nova);
				atualizarReferenciaSessaoSeAtiva(conta, nova);
			}
		}
	}

	/**
	 * Atualiza os atributos da carteira de dinheiro existente in-place ou converte conta bancária para carteira removendo dados bancários (RF3.3, RF3.3.1, RF3.4).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, Float saldo, java.util.Date dataDeReferencia) {
		int indice = buscarIndiceContaBancaria(nomeDaContaBancaria);
		if (indice < 0) {
			return;
		}
		ContaBancaria conta = contas.get(indice);
		if (conta instanceof CarteiraDeDinheiro) {
			conta.setTipo(tipo);
			conta.setSaldo(saldo);
			conta.setDataDeReferencia(dataDeReferencia);
		} else {
			ContaBancaria nova = criarConta(conta.getNomeDaContaBancaria(), tipo, saldo, dataDeReferencia);
			if (nova != null) {
				copiarMetadadosConta(conta, nova);
				contas.set(indice, nova);
				atualizarReferenciaSessaoSeAtiva(conta, nova);
			}
		}
	}

	private int buscarIndiceContaBancaria(String nomeDaContaBancaria) {
		if (nomeDaContaBancaria == null) return -1;
		for (int i = 0; i < contas.size(); i++) {
			if (nomeDaContaBancaria.equalsIgnoreCase(contas.get(i).getNomeDaContaBancaria())) {
				return i;
			}
		}
		return -1;
	}

	private void copiarMetadadosConta(ContaBancaria origem, ContaBancaria destino) {
		if (origem.getStatus() != null) {
			destino.setStatus(origem.getStatus());
		}
		destino.setPossuiMovimentacoes(origem.possuiMovimentacoes());
		destino.setPossuiCartoesVinculados(origem.possuiCartoesVinculados());
		destino.setPeriodoAberto(origem.isPeriodoAberto());
	}

	private void atualizarReferenciaSessaoSeAtiva(ContaBancaria antiga, ContaBancaria nova) {
		Sessao sessao = Sessao.getInstancia();
		if (sessao.getContaAtiva() == antiga) {
			sessao.setContaAtiva(nova);
		}
	}

	public void atualizarContaBancaria() {
		// Sobrecarga sem argumentos prevista no DCD
	}

	/**
	 * Cria instâncias polimórficas de contas bancárias (Conta Corrente ou Poupança) (RF3.1, RN03, RN04).
	 */
	public ContaBancaria criarConta(String nomeDaContaBancaria, String tipo, Float saldo, java.util.Date dataDeReferencia,
			String nomeDoBanco, int numeroDaAgencia, int numeroDaConta) {
		if (tipo != null && tipo.equalsIgnoreCase("conta corrente")) {
			return ContaCorrente.criar(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
		} else if (tipo != null && (tipo.equalsIgnoreCase("poupanca") || tipo.equalsIgnoreCase("poupança"))) {
			return Poupanca.criar(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
		}
		return null;
	}

	/**
	 * Cria instâncias polimórficas de Carteira de Dinheiro (RF3.1, RN02, RN04).
	 */
	public ContaBancaria criarConta(String nomeDaContaBancaria, String tipo, Float saldo, java.util.Date dataDeReferencia) {
		if (tipo != null && tipo.equalsIgnoreCase("carteira de dinheiro")) {
			return CarteiraDeDinheiro.criar(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
		}
		return null;
	}

	public ContaBancaria criarConta() {
		// Método fábrica previsto no DCD
		return null;
	}

	public void adicionarConta(ContaBancaria conta) {
		if (conta != null && !contas.contains(conta)) {
			contas.add(conta);
		}
	}

	public void adicionarConta() {
		// Sobrecarga sem argumentos prevista no DCD
	}

}
