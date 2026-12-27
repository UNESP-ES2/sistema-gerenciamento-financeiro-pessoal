package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;

/**
 * Entidade de domínio PerfilDeUsuario derivada do Astah (DCD).
 * Representa o titular da base financeira e agrega as contas bancárias sincronizadas com o RepositorioDeContas (SQLite).
 */
public class PerfilDeUsuario {

	private String nome;
	private String senha;
	private ArrayList<ContaBancaria> contas = new ArrayList<>();
	private RepositorioDeContas repositorioDeContas;

	public PerfilDeUsuario() {
	}

	public PerfilDeUsuario(String nome, String senha) {
		this.nome = nome;
		this.senha = senha;
	}

	public void setRepositorioDeContas(RepositorioDeContas repositorioDeContas) {
		this.repositorioDeContas = repositorioDeContas;
	}

	private RepositorioDeContas getRepositorioDeContas() {
		if (this.repositorioDeContas == null) {
			this.repositorioDeContas = new RepositorioDeContas();
		}
		return this.repositorioDeContas;
	}

	/**
	 * Recarrega as contas persistidas no SQLite para a memória do perfil ativo (Seção 3.1.3).
	 */
	public void carregarContasDoBanco() {
		this.contas = getRepositorioDeContas().obterContas();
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
		if (this.contas.isEmpty()) {
			ArrayList<ContaBancaria> doBanco = getRepositorioDeContas().obterContas();
			if (!doBanco.isEmpty()) {
				this.contas = doBanco;
			}
		}
		return contas;
	}

	public ContaBancaria buscarContaBancaria(String nomeDaContaBancaria) {
		return buscarContaBancaria(nomeDaContaBancaria, -1);
	}

	/**
	 * Busca conta por identificador único (prioritário) ou nome de identificação (DCD Sprint 2, RF4.7.1).
	 */
	public ContaBancaria buscarContaBancaria(String nomeDaConta, int identificadorDaConta) {
		if (identificadorDaConta > 0) {
			for (ContaBancaria c : contas) {
				if (c.getIdentificador() == identificadorDaConta) {
					return c;
				}
			}
		}
		if (nomeDaConta != null) {
			for (ContaBancaria c : contas) {
				if (nomeDaConta.equalsIgnoreCase(c.getNomeDaContaBancaria())) {
					return c;
				}
			}
		}
		return null;
	}

	public void buscarContaBancaria() {
		// Sobrecarga sem argumentos prevista no DCD
	}

	/**
	 * Atualiza os atributos da conta bancária existente in-place ou converte a subclasse e persiste no SQLite (RF3.3, RF3.3.1, RF3.4).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		atualizarContaBancariaPorIdentificador(-1, nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
	}

	public void atualizarContaBancariaPorIdentificador(int identificador, String nomeDaContaBancaria, String tipo, BigDecimal saldo,
			Date dataDeReferencia, String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		int indice = buscarIndiceContaBancaria(nomeDaContaBancaria, identificador);
		if (indice < 0) {
			return;
		}

		ContaBancaria conta = contas.get(indice);
		boolean ehPoupanca = tipo != null && (tipo.equalsIgnoreCase("poupanca") || tipo.equalsIgnoreCase("poupança"));
		boolean ehCorrente = tipo != null && tipo.equalsIgnoreCase("conta corrente");
		BigDecimal valorNormalizado = ContaBancaria.normalizarValorMonetario(saldo);
		boolean temMovimentacoes = contaPossuiMovimentacoesPersistidas(conta);

		if (ehCorrente && conta instanceof ContaCorrente cc) {
			cc.setNomeDaContaBancaria(nomeDaContaBancaria);
			cc.setTipo(tipo);
			if (!temMovimentacoes) {
				cc.setSaldo(valorNormalizado);
				cc.setSaldoInicial(valorNormalizado);
			}
			cc.setDataDeReferencia(dataDeReferencia);
			cc.setNomeDoBanco(nomeDoBanco);
			cc.setNumeroDaAgencia(numeroDaAgencia);
			cc.setNumeroDaConta(numeroDaConta);
			getRepositorioDeContas().atualizarConta(cc);
		} else if (ehPoupanca && conta instanceof Poupanca p) {
			p.setNomeDaContaBancaria(nomeDaContaBancaria);
			p.setTipo(tipo);
			if (!temMovimentacoes) {
				p.setSaldo(valorNormalizado);
				p.setSaldoInicial(valorNormalizado);
			}
			p.setDataDeReferencia(dataDeReferencia);
			p.setNomeDoBanco(nomeDoBanco);
			p.setNumeroDaAgencia(numeroDaAgencia);
			p.setNumeroDaConta(numeroDaConta);
			getRepositorioDeContas().atualizarConta(p);
		} else if (ehCorrente || ehPoupanca) {
			ContaBancaria nova = criarConta(nomeDaContaBancaria, tipo, valorNormalizado, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
			if (nova != null) {
				copiarMetadadosConta(conta, nova);
				contas.set(indice, nova);
				getRepositorioDeContas().atualizarConta(nova);
				atualizarReferenciaSessaoSeAtiva(conta, nova);
			}
		}
	}

	/**
	 * Atualiza os atributos da carteira de dinheiro existente in-place ou converte conta bancária para carteira no SQLite (RF3.3, RF3.3.1, RF3.4).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		atualizarContaBancariaPorIdentificador(-1, nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
	}

	public void atualizarContaBancariaPorIdentificador(int identificador, String nomeDaContaBancaria, String tipo, BigDecimal saldo,
			Date dataDeReferencia) {
		int indice = buscarIndiceContaBancaria(nomeDaContaBancaria, identificador);
		if (indice < 0) {
			return;
		}

		ContaBancaria conta = contas.get(indice);
		BigDecimal valorNormalizado = ContaBancaria.normalizarValorMonetario(saldo);
		boolean temMovimentacoes = contaPossuiMovimentacoesPersistidas(conta);

		if (conta instanceof CarteiraDeDinheiro) {
			conta.setNomeDaContaBancaria(nomeDaContaBancaria);
			conta.setTipo(tipo);
			if (!temMovimentacoes) {
				conta.setSaldo(valorNormalizado);
				conta.setSaldoInicial(valorNormalizado);
			}
			conta.setDataDeReferencia(dataDeReferencia);
			getRepositorioDeContas().atualizarConta(conta);
		} else {
			ContaBancaria nova = criarConta(nomeDaContaBancaria, tipo, valorNormalizado, dataDeReferencia);
			if (nova != null) {
				copiarMetadadosConta(conta, nova);
				contas.set(indice, nova);
				getRepositorioDeContas().atualizarConta(nova);
				atualizarReferenciaSessaoSeAtiva(conta, nova);
			}
		}
	}

	private boolean contaPossuiMovimentacoesPersistidas(ContaBancaria conta) {
		if (conta == null) {
			return false;
		}
		if (conta.possuiMovimentacoes()) {
			return true;
		}
		return conta.getIdentificador() > 0 && new RepositorioDeLancamentos().contaPossuiMovimentacoes(conta.getIdentificador());
	}

	/**
	 * Persiste alterações de status ou saldo de uma conta já cadastrada no SQLite (Seção 3.1.3).
	 */
	public void persistirAlteracaoConta(ContaBancaria conta) {
		if (conta != null) {
			getRepositorioDeContas().atualizarConta(conta);
		}
	}

	private int buscarIndiceContaBancaria(String nomeDaContaBancaria, int identificador) {
		if (identificador > 0) {
			for (int i = 0; i < contas.size(); i++) {
				if (contas.get(i).getIdentificador() == identificador) {
					return i;
				}
			}
		}
		if (nomeDaContaBancaria == null) return -1;
		for (int i = 0; i < contas.size(); i++) {
			if (nomeDaContaBancaria.equalsIgnoreCase(contas.get(i).getNomeDaContaBancaria())) {
				return i;
			}
		}
		return -1;
	}

	private void copiarMetadadosConta(ContaBancaria origem, ContaBancaria destino) {
		destino.setIdentificador(origem.getIdentificador());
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
	public ContaBancaria criarConta(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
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
	public ContaBancaria criarConta(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		if (tipo != null && tipo.equalsIgnoreCase("carteira de dinheiro")) {
			return CarteiraDeDinheiro.criar(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
		}
		return null;
	}

	public ContaBancaria criarConta() {
		// Método fábrica previsto no DCD
		return null;
	}

	/**
	 * Adiciona conta ao perfil e persiste no RepositorioDeContas (mensagem 4.1 de cadastrarContaBancaria).
	 */
	public void adicionarConta(ContaBancaria conta) {
		if (conta != null && !contas.contains(conta)) {
			if (conta.getIdentificador() <= 0) {
				getRepositorioDeContas().salvarConta(conta);
			}
			contas.add(conta);
		}
	}

	public void adicionarConta() {
		// Sobrecarga sem argumentos prevista no DCD
	}

}
