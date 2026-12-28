package br.unesp.fct.sgfp.controller;

import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaCadastrarContaBancaria;
import br.unesp.fct.sgfp.view.TelaConsultaContaBancaria;
import br.unesp.fct.sgfp.view.TelaConta;
import br.unesp.fct.sgfp.view.TelaEditarContaBancaria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;

/**
 * Controlador GRASP do caso de uso de Contas Bancárias derivado do Astah (Seção 3.1.2 e 3.1.3).
 * Atualizado para o DCD da Sprint 2 com precisão decimal BigDecimal (RNF4.1), String em agência/conta (RF3.1.2)
 * e persistência delegada ao PerfilDeUsuario/RepositorioDeContas.
 */
public class ControladorContaBancaria {
	private TelaCadastrarContaBancaria telaCadastrarContaBancaria;
	private TelaConsultaContaBancaria telaConsultaContaBancaria;
	private TelaEditarContaBancaria telaEditarContaBancaria;
	private TelaConta telaConta;
	private PerfilDeUsuario perfil;

	public ControladorContaBancaria() {
		if (Sessao.getInstancia().isAutenticado()) {
			this.perfil = Sessao.getInstancia().getPerfilAtivo();
		}
	}

	public ControladorContaBancaria(PerfilDeUsuario perfil) {
		this.perfil = perfil;
	}

	public void setTelaCadastrarContaBancaria(TelaCadastrarContaBancaria telaCadastrarContaBancaria) {
		this.telaCadastrarContaBancaria = telaCadastrarContaBancaria;
	}

	public void setTelaConsultaContaBancaria(TelaConsultaContaBancaria telaConsultaContaBancaria) {
		this.telaConsultaContaBancaria = telaConsultaContaBancaria;
	}

	public void setTelaEditarContaBancaria(TelaEditarContaBancaria telaEditarContaBancaria) {
		this.telaEditarContaBancaria = telaEditarContaBancaria;
	}

	public void setTelaConta(TelaConta telaConta) {
		this.telaConta = telaConta;
	}

	public void setPerfil(PerfilDeUsuario perfil) {
		this.perfil = perfil;
	}

	private PerfilDeUsuario getPerfilAtual() {
		if (this.perfil != null) {
			return this.perfil;
		}
		if (Sessao.getInstancia().isAutenticado()) {
			return Sessao.getInstancia().getPerfilAtivo();
		}
		return null;
	}

	/**
	 * Altera a conta bancária ativa listando todas as contas do perfil (RF3.5).
	 */
	public void alterarContaBancaria() {
		PerfilDeUsuario p = Sessao.getInstancia().getPerfilAtivo();
		if (p == null) {
			p = getPerfilAtual();
		}

		if (p != null) {
			ArrayList<ContaBancaria> contas = p.obterContas();

			if (telaConta != null) {
				telaConta.exibirListaContas(contas);
			}
		}
	}

	/**
	 * Cadastra conta bancária das modalidades Conta Corrente ou Poupança (RF3.1, RN03, RN04, RNF4.1).
	 */
	public void cadastrarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		boolean validacao = ContaBancaria.validarEntradas(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);

		if (!validacao) {
			if (telaCadastrarContaBancaria != null) {
				String erro = ContaBancaria.obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
				telaCadastrarContaBancaria.exibirMensagemErro(erro != null ? erro : "Dados bancários inválidos.");
			}
			return;
		}

		PerfilDeUsuario perfilAtual = getPerfilAtual();
		if (perfilAtual != null) {
			ContaBancaria conta = perfilAtual.criarConta(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
			perfilAtual.adicionarConta(conta);
		} else {
			if (telaCadastrarContaBancaria != null) {
				telaCadastrarContaBancaria.exibirMensagemErro("Nenhum perfil ativo na sessão.");
			}
			return;
		}

		if (telaCadastrarContaBancaria != null) {
			telaCadastrarContaBancaria.exibirMensagemConfirmacao();
		}
	}

	/**
	 * Cadastra conta da modalidade Carteira de Dinheiro (RF3.1, RN02, RN04, RNF4.1).
	 */
	public void cadastrarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		boolean validacao = ContaBancaria.validarEntradas(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);

		if (!validacao) {
			if (telaCadastrarContaBancaria != null) {
				String erro = ContaBancaria.obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
				telaCadastrarContaBancaria.exibirMensagemErro(erro != null ? erro : "Dados da carteira inválidos.");
			}
			return;
		}

		PerfilDeUsuario perfilAtual = getPerfilAtual();
		if (perfilAtual != null) {
			ContaBancaria conta = perfilAtual.criarConta(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
			perfilAtual.adicionarConta(conta);
		} else {
			if (telaCadastrarContaBancaria != null) {
				telaCadastrarContaBancaria.exibirMensagemErro("Nenhum perfil ativo na sessão.");
			}
			return;
		}

		if (telaCadastrarContaBancaria != null) {
			telaCadastrarContaBancaria.exibirMensagemConfirmacao();
		}
	}

	public void cadastrarContaBancaria() {
		// Sobrecarga sem argumentos prevista no DCD
	}

	/**
	 * Inativa a conta bancária preservando histórico e saldos, persistindo no SQLite (RF3.6, RN05).
	 */
	public void inativarContaBancaria(String nomeDaContaBancaria) {
		inativarContaBancaria(nomeDaContaBancaria, -1);
	}

	public void inativarContaBancaria(String nomeDaContaBancaria, int identificador) {
		PerfilDeUsuario perfilAtual = getPerfilAtual();

		if (perfilAtual != null) {
			ContaBancaria conta = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);

			if (conta != null) {
				conta.setStatus("inativa");
				perfilAtual.persistirAlteracaoConta(conta);
			}
		}
	}

	/**
	 * Reativa a conta bancária preservando histórico e saldos, persistindo no SQLite (RF3.7, RN05).
	 */
	public void reativarContaBancaria(String nomeDaContaBancaria) {
		reativarContaBancaria(nomeDaContaBancaria, -1);
	}

	public void reativarContaBancaria(String nomeDaContaBancaria, int identificador) {
		PerfilDeUsuario perfilAtual = getPerfilAtual();

		if (perfilAtual != null) {
			ContaBancaria conta = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);

			if (conta != null) {
				conta.setStatus("ativa");
				perfilAtual.persistirAlteracaoConta(conta);
			}
		}
	}

	/**
	 * Consulta a conta bancária pelo nome (ou identificador) e envia para exibição na tela (RF3.2).
	 */
	public void consultarContaBancaria(String nomeDaContaBancaria) {
		consultarContaBancaria(nomeDaContaBancaria, -1);
	}

	public void consultarContaBancaria(String nomeDaContaBancaria, int identificador) {
		PerfilDeUsuario perfilAtual = getPerfilAtual();

		if (perfilAtual != null) {
			perfilAtual.obterContas();
			ContaBancaria conta = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);

			if (telaConsultaContaBancaria != null) {
				if (conta == null) {
					telaConsultaContaBancaria.exibirMensagemErro("Conta bancária não encontrada.");
				}
				telaConsultaContaBancaria.exibirContaBancaria(conta);
			}
		}
	}

	/**
	 * Busca a conta bancária no PerfilDeUsuario e envia para exibição na tela de edição (RF3.3).
	 */
	public void obterConta(String nomeDaContaBancaria) {
		obterConta(nomeDaContaBancaria, -1);
	}

	public void obterConta(String nomeDaContaBancaria, int identificador) {
		PerfilDeUsuario perfilAtual = getPerfilAtual();

		if (perfilAtual != null) {
			ContaBancaria conta = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);

			if (telaEditarContaBancaria != null) {
				if (conta == null) {
					telaEditarContaBancaria.exibirMensagemErro("Conta bancária não encontrada.");
				}
				telaEditarContaBancaria.exibirContaBancaria(conta);
			}
		}
	}

	/**
	 * Atualiza os dados de Conta Corrente ou Poupança (RF3.3, RF3.3.1, RF3.4, RN03, RN04).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		atualizarContaBancaria(-1, nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
	}

	public void atualizarContaBancaria(int identificador, String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia,
			String nomeDoBanco, String numeroDaAgencia, String numeroDaConta) {
		boolean validacao = ContaBancaria.validarEntradas(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);

		if (!validacao) {
			if (telaEditarContaBancaria != null) {
				String erro = ContaBancaria.obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
				telaEditarContaBancaria.exibirMensagemErro(erro != null ? erro : "Dados bancários inválidos.");
			}
			return;
		}

		PerfilDeUsuario perfilAtual = getPerfilAtual();
		if (perfilAtual != null) {
			ContaBancaria existente = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);
			if (existente == null) {
				if (telaEditarContaBancaria != null) {
					telaEditarContaBancaria.exibirMensagemErro("Conta bancária não encontrada.");
				}
				return;
			}
			if (!validarRegrasDeAlteracao(existente, tipo, saldo, dataDeReferencia)) {
				return;
			}
			perfilAtual.atualizarContaBancariaPorIdentificador(identificador, nomeDaContaBancaria, tipo, saldo, dataDeReferencia, nomeDoBanco, numeroDaAgencia, numeroDaConta);
		}

		if (telaEditarContaBancaria != null) {
			telaEditarContaBancaria.exibirMensagemConfirmacao();
		}
	}

	/**
	 * Atualiza os dados de Carteira de Dinheiro (RF3.3, RF3.3.1, RF3.4, RN02, RN04).
	 */
	public void atualizarContaBancaria(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		atualizarContaBancaria(-1, nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
	}

	public void atualizarContaBancaria(int identificador, String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		boolean validacao = ContaBancaria.validarEntradas(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);

		if (!validacao) {
			if (telaEditarContaBancaria != null) {
				String erro = ContaBancaria.obterErroValidacao(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
				telaEditarContaBancaria.exibirMensagemErro(erro != null ? erro : "Dados da carteira inválidos.");
			}
			return;
		}

		PerfilDeUsuario perfilAtual = getPerfilAtual();
		if (perfilAtual != null) {
			ContaBancaria existente = perfilAtual.buscarContaBancaria(nomeDaContaBancaria, identificador);
			if (existente == null) {
				if (telaEditarContaBancaria != null) {
					telaEditarContaBancaria.exibirMensagemErro("Conta bancária não encontrada.");
				}
				return;
			}
			if (!validarRegrasDeAlteracao(existente, tipo, saldo, dataDeReferencia)) {
				return;
			}
			perfilAtual.atualizarContaBancariaPorIdentificador(identificador, nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
		}

		if (telaEditarContaBancaria != null) {
			telaEditarContaBancaria.exibirMensagemConfirmacao();
		}
	}

	/**
	 * Seleciona a conta bancária no perfil ativo e define como conta ativa da sessão (Seção 3.1.2 - DCD Sprint 2, RF3.5).
	 */
	public void selecionarContaBancaria(ContaBancaria conta) {
		if (conta == null) {
			return;
		}

		ContaBancaria contaLocalizada = null;
		PerfilDeUsuario perfilAtual = getPerfilAtual();
		if (perfilAtual != null) {
			contaLocalizada = perfilAtual.buscarContaBancaria(conta.getNomeDaContaBancaria(), conta.getIdentificador());
		}

		if (contaLocalizada == null) {
			contaLocalizada = conta;
		}

		Sessao.getInstancia().setContaAtiva(contaLocalizada);
	}

	public void selecionarContaBancaria() {
		// Sobrecarga sem argumentos prevista no DCD
	}

	/**
	 * Valida restrições de alteração de tipo (RF3.3.1) e de saldo inicial/data de referência (RF3.4, RN04).
	 */
	private boolean validarRegrasDeAlteracao(ContaBancaria existente, String novoTipo, BigDecimal novoSaldo, Date novaData) {
		boolean temMovimentacoes = existente.possuiMovimentacoes()
				|| (existente.getIdentificador() > 0 && new RepositorioDeLancamentos().contaPossuiMovimentacoes(existente.getIdentificador()));

		if (!normalizarTipo(existente.getTipo()).equals(normalizarTipo(novoTipo))
				&& (temMovimentacoes || existente.possuiCartoesVinculados())) {
			if (telaEditarContaBancaria != null) {
				telaEditarContaBancaria.exibirMensagemErro("Não é possível alterar o tipo da conta pois existem movimentações ou cartões vinculados.");
			}
			return false;
		}

		boolean saldoAlterado = !saldoIgual(existente.getSaldo(), novoSaldo);
		boolean dataAlterada = !dataIgual(existente.getDataDeReferencia(), novaData);
		if (saldoAlterado || dataAlterada) {
			if (temMovimentacoes || !existente.isPeriodoAberto()) {
				if (telaEditarContaBancaria != null) {
					telaEditarContaBancaria.exibirMensagemErro("Não é possível alterar o saldo inicial ou a data de referência quando há movimentações vinculadas ou o período está encerrado.");
				}
				return false;
			}
			if (ehMesAnterior(existente.getDataDeReferencia()) || ehMesAnterior(novaData)) {
				if (telaEditarContaBancaria != null) {
					telaEditarContaBancaria.exibirMensagemErro("Não é possível alterar o saldo inicial ou a data de referência envolvendo meses anteriores ao mês corrente.");
				}
				return false;
			}
		}

		return true;
	}

	private String normalizarTipo(String tipo) {
		if (tipo == null) return "";
		String limpo = tipo.trim().toLowerCase();
		if (limpo.equals("poupança")) return "poupanca";
		return limpo;
	}

	private boolean saldoIgual(BigDecimal a, BigDecimal b) {
		if (a == null && b == null) return true;
		if (a == null || b == null) return false;
		return ContaBancaria.normalizarValorMonetario(a).compareTo(ContaBancaria.normalizarValorMonetario(b)) == 0;
	}

	private boolean dataIgual(Date a, Date b) {
		if (a == null && b == null) return true;
		if (a == null || b == null) return false;
		return converterParaLocalDate(a).equals(converterParaLocalDate(b));
	}

	private boolean ehMesAnterior(Date data) {
		if (data == null) {
			return false;
		}
		return YearMonth.from(converterParaLocalDate(data)).isBefore(YearMonth.now());
	}

	private LocalDate converterParaLocalDate(Date data) {
		if (data instanceof java.sql.Date sqlDate) {
			return sqlDate.toLocalDate();
		}
		return data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
	}

}
