package br.unesp.fct.sgfp.controller;

import br.unesp.fct.sgfp.model.Cartao;
import br.unesp.fct.sgfp.model.CompraEmCartao;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaEditarRegistro;
import br.unesp.fct.sgfp.view.TelaEditarTransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaLancamentosFinanceiros;
import br.unesp.fct.sgfp.view.TelaRegistrarCompraEmCartao;
import br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum;
import br.unesp.fct.sgfp.view.TelaRegistrarTransferenciaInterna;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Controlador GRASP do módulo de Lançamentos Financeiros derivado do Astah (Seção 3.1.4).
 * Implementa registro, edição, exclusão e confirmação de previsões com precisão BigDecimal (RNF4.1)
 * e persistência atômica no SQLite (RF4.36, RNF3.1).
 */
public class ControladorLancamentoFinanceiro {

	private final RepositorioDeLancamentos repositorio;
	private TelaRegistrarLancamentoFinanceiroComum telaComum;
	private TelaRegistrarTransferenciaInterna telaTransferencia;
	private TelaRegistrarCompraEmCartao telaCompraCartao;
	private TelaEditarRegistro telaEditarRegistro;
	private TelaEditarTransferenciaInterna telaEditarTransferencia;
	private TelaLancamentosFinanceiros telaLancamentosFinanceiros;
	private List<ContaBancaria> contasReferencia;
	private List<Cartao> cartoesReferencia;
	private ControladorRecorrenciaMensal controladorRecorrencia;

	public ControladorLancamentoFinanceiro() {
		this.repositorio = new RepositorioDeLancamentos();
	}

	public ControladorLancamentoFinanceiro(RepositorioDeLancamentos repositorio) {
		this.repositorio = repositorio != null ? repositorio : new RepositorioDeLancamentos();
	}

	public void setTelaComum(TelaRegistrarLancamentoFinanceiroComum telaComum) {
		this.telaComum = telaComum;
	}

	public void setTelaTransferencia(TelaRegistrarTransferenciaInterna telaTransferencia) {
		this.telaTransferencia = telaTransferencia;
	}

	public void setTelaCompraCartao(TelaRegistrarCompraEmCartao telaCompraCartao) {
		this.telaCompraCartao = telaCompraCartao;
	}

	public void setTelaEditarRegistro(TelaEditarRegistro telaEditarRegistro) {
		this.telaEditarRegistro = telaEditarRegistro;
	}

	public void setTelaEditarTransferencia(TelaEditarTransferenciaInterna telaEditarTransferencia) {
		this.telaEditarTransferencia = telaEditarTransferencia;
	}

	public void setTelaLancamentosFinanceiros(TelaLancamentosFinanceiros telaLancamentosFinanceiros) {
		this.telaLancamentosFinanceiros = telaLancamentosFinanceiros;
	}

	public void setContasReferencia(List<ContaBancaria> contasReferencia) {
		this.contasReferencia = contasReferencia;
	}

	public void setCartoesReferencia(List<Cartao> cartoesReferencia) {
		this.cartoesReferencia = cartoesReferencia;
	}

	public void setControladorRecorrencia(ControladorRecorrenciaMensal controladorRecorrencia) {
		this.controladorRecorrencia = controladorRecorrencia;
	}

	/**
	 * Consulta lançamentos financeiros filtrados por natureza e mês do ano corrente (Diagrama Exibir lançamentos financeiros, RF4.32, RF4.9, RN29).
	 */
	public ArrayList<LancamentoFinanceiro> consultarLancamentosFinanceiros(String filtro, int mes) {
		YearMonth competencia = (mes >= 1 && mes <= 12) ? YearMonth.of(YearMonth.now().getYear(), mes) : null;
		return consultarLancamentosFinanceiros(filtro, competencia);
	}

	public ArrayList<LancamentoFinanceiro> consultarLancamentosFinanceiros(String filtro, YearMonth competencia) {
		if (competencia == null || competencia.equals(YearMonth.now())) {
			sincronizarPrevisoesMesCorrente();
		}
		return repositorio.buscarPorFiltroECompetencia(filtro, competencia, obterContasConhecidas(), cartoesReferencia);
	}

	/**
	 * Consulta movimentações em que a conta selecionada participa como conta direta, origem ou destino (Diagrama Exibir lançamentos financeiros de uma conta, RF4.33).
	 */
	public ArrayList<LancamentoFinanceiro> consultarLancamentosFinanceirosDeContaSelecionada(ContaBancaria conta) {
		if (conta == null || conta.getIdentificador() <= 0) {
			return new ArrayList<>();
		}
		sincronizarPrevisoesMesCorrente();
		return repositorio.buscarPorConta(conta.getIdentificador(), obterContasConhecidas(), cartoesReferencia);
	}

	/**
	 * Localiza um lançamento financeiro completo por identificador para visualização de detalhes (Diagrama Ver detalhes de lançamento financeiro, RF4.35).
	 */
	public LancamentoFinanceiro encontrarDetalhes(int identificarDoLancamentoFinanceiroSelecionado) {
		return buscarLancamento(identificarDoLancamentoFinanceiroSelecionado);
	}

	/**
	 * Consulta compras vinculadas a um cartão de crédito selecionado (Diagrama Exibir compras de cartão selecionado, RF4.34).
	 */
	public ArrayList<CompraEmCartao> exibirLancamentosDoCartaoSelecionado(int identificadorCartao) {
		if (identificadorCartao <= 0) {
			return new ArrayList<>();
		}
		return repositorio.buscarComprasPorCartao(identificadorCartao, obterContasConhecidas(), cartoesReferencia);
	}

	/**
	 * Determina o sinal do impacto financeiro de um lançamento na perspectiva da conta consultada (RF4.33).
	 */
	public String obterSinalEfeitoNaConta(LancamentoFinanceiro lancamento, ContaBancaria conta) {
		if (lancamento == null || conta == null) {
			return "";
		}
		if (lancamento instanceof Registro reg) {
			if ("receita".equalsIgnoreCase(reg.getNatureza())) {
				return "+";
			}
			if ("despesa".equalsIgnoreCase(reg.getNatureza())) {
				return "-";
			}
		} else if (lancamento instanceof TransferenciaInterna trans) {
			if (trans.getContaOrigem() != null && saoMesmaConta(trans.getContaOrigem(), conta)) {
				return "-";
			}
			if (trans.getContaDestino() != null && saoMesmaConta(trans.getContaDestino(), conta)) {
				return "+";
			}
		}
		return "";
	}

	/**
	 * Direciona o fluxo para a tela específica de acordo com o tipo de lançamento escolhido (Seção 3.1.4).
	 */
	public void escolherLancamento(String tipo) {
		if (tipo == null) {
			return;
		}
		String normalizado = tipo.trim().toLowerCase();
		if ("registro".equals(normalizado)) {
			if (telaComum != null) {
				telaComum.exibir();
			}
		} else if ("transferência interna".equals(normalizado) || "transferencia interna".equals(normalizado)) {
			if (telaTransferencia != null) {
				telaTransferencia.exibir();
			}
		} else if ("compra em cartão".equals(normalizado) || "compra em cartao".equals(normalizado)) {
			if (telaCompraCartao != null) {
				telaCompraCartao.exibir();
			}
		}
	}

	public boolean validarInformacoes(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario, String descricao) {
		return obterErroValidacaoCamposRegistro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, descricao) == null;
	}

	public boolean validarInformacoes(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		return obterErroValidacaoRegistro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, descricao, conta) == null;
	}

	/**
	 * Registra um lançamento financeiro comum (receita ou despesa) em conta bancária ativa (RF4.1, RF4.1.1, RF4.4).
	 */
	public Registro registrarLancamentoFinanceiro(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		if (!validarInformacoes(valor, natureza, situacao, dataPrevistaRealizacao, competencia, horario, descricao, conta)) {
			if (telaComum != null) {
				telaComum.exibirMensagemErro(obterErroValidacaoRegistro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, descricao, conta));
			}
			return null;
		}

		YearMonth compFinal = competencia != null ? competencia : YearMonth.from(dataPrevistaRealizacao);
		Registro registro = criarLancamentoFinanceiro(valor, natureza, situacao, dataPrevistaRealizacao, compFinal, horario, descricao, conta);

		List<SnapshotConta> snapshots = capturarSnapshots(conta);
		ContaBancaria contaParaSaldo = null;
		if ("realizado".equals(registro.getSituacao())) {
			conta.alterarSaldo(registro.getValor(), registro.getNatureza());
			contaParaSaldo = conta;
		}
		conta.setPossuiMovimentacoes(true);

		try {
			repositorio.salvarRegistroComSaldo(registro, contaParaSaldo);
		} catch (RuntimeException e) {
			restaurarSnapshots(snapshots);
			throw e;
		}
		if (telaComum != null) {
			telaComum.exibirMensagemConfirmacao(registro);
		}
		return registro;
	}

	public Registro criarLancamentoFinanceiro(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		return new Registro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, horario, descricao, conta);
	}

	public boolean validarInformacoes(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		return obterErroValidacaoTransferencia(valor, dataDeRealizacao, contaOrigem, contaDestino) == null;
	}

	/**
	 * Registra uma transferência interna atômica entre duas contas ativas e distintas (RF4.7, RF4.10, RF4.36).
	 */
	public TransferenciaInterna registrarTransferenciaInterna(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		if (!validarInformacoes(valor, dataDeRealizacao, contaOrigem, contaDestino)) {
			if (telaTransferencia != null) {
				telaTransferencia.exibirMensagemErro(obterErroValidacaoTransferencia(valor, dataDeRealizacao, contaOrigem, contaDestino));
			}
			return null;
		}

		TransferenciaInterna transferencia = criarTransferenciaInterna(valor, dataDeRealizacao, contaOrigem, contaDestino);
		List<SnapshotConta> snapshots = capturarSnapshots(contaOrigem, contaDestino);
		contaOrigem.diminuirSaldo(transferencia.getValor());
		contaDestino.aumentarSaldo(transferencia.getValor());
		contaOrigem.setPossuiMovimentacoes(true);
		contaDestino.setPossuiMovimentacoes(true);

		try {
			repositorio.salvarTransferenciaAtomica(transferencia);
		} catch (RuntimeException e) {
			restaurarSnapshots(snapshots);
			throw e;
		}
		if (telaTransferencia != null) {
			telaTransferencia.exibirMensagemConfirmacao(transferencia);
		}
		return transferencia;
	}

	public TransferenciaInterna criarTransferenciaInterna(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		return new TransferenciaInterna(valor, dataDeRealizacao, contaOrigem, contaDestino);
	}

	public boolean validarInformacoes(Cartao cartao, BigDecimal valor, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		return obterErroValidacaoCompraCartao(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao) == null;
	}

	/**
	 * Registra uma compra realizada à vista ou parcelada em cartão de crédito (RF4.1.2, RN13, RN14, RN16).
	 * DESVIO DCD (Astah Sprint 2): parâmetro valor em BigDecimal (RNF4.1) em vez de boolean, e atualização do limite
	 * aplicada no Cartao em vez de ContaBancaria conforme RF5.3 e RF5.5.
	 */
	public CompraEmCartao registrarCompraEmCartao(Cartao cartao, BigDecimal valor, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		if (!validarInformacoes(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao)) {
			if (telaCompraCartao != null) {
				telaCompraCartao.exibirMensagemErro(obterErroValidacaoCompraCartao(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao));
			}
			return null;
		}

		CompraEmCartao compra = criarCompraEmCartao(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao);
		cartao.comprometerLimite(compra.getValorTotal());
		repositorio.salvarCompraEmCartao(compra);

		if (telaCompraCartao != null) {
			telaCompraCartao.exibirMensagemConfirmacao(compra);
		}
		return compra;
	}

	public CompraEmCartao criarCompraEmCartao(Cartao cartao, BigDecimal valor, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		return new CompraEmCartao(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao);
	}

	/**
	 * Edita receita ou despesa do mês corrente revertendo o efeito anterior e aplicando o novo atomicamente (RF4.5, RF4.6).
	 */
	public boolean editarRegistroFinanceiro(int idLancamento, BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		LancamentoFinanceiro encontrado = buscarLancamento(idLancamento);
		if (!(encontrado instanceof Registro existente)) {
			notificarErroEdicaoRegistro("Lançamento financeiro não encontrado.");
			return false;
		}
		if (!LancamentoFinanceiro.ehMesCorrente(existente.getCompetencia())) {
			notificarErroEdicaoRegistro("Somente lançamentos do mês corrente podem ser editados.");
			return false;
		}
		if ("cancelado".equalsIgnoreCase(existente.getSituacao())) {
			notificarErroEdicaoRegistro("Lançamentos cancelados não podem ser editados.");
			return false;
		}
		if (existente.getIdRecorrencia() != null && "previsto".equalsIgnoreCase(existente.getSituacao())) {
			notificarErroEdicaoRegistro("Previsões originadas de recorrência mensal devem ser editadas na tela de Recorrências Mensais.");
			return false;
		}

		if (!validarInformacoes(valor, natureza, situacao, dataPrevistaRealizacao, competencia, horario, descricao, conta)) {
			notificarErroEdicaoRegistro(obterErroValidacaoRegistro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, descricao, conta));
			return false;
		}

		ContaBancaria contaAntiga = existente.getConta();
		BigDecimal valorAntigo = existente.getValor();
		String naturezaAntiga = existente.getNatureza();
		String situacaoAntiga = existente.getSituacao();

		boolean mesmaContaPorId = contaAntiga != null && conta != null
				&& contaAntiga.getIdentificador() > 0
				&& contaAntiga.getIdentificador() == conta.getIdentificador();
		ContaBancaria contaParaEstorno = mesmaContaPorId ? conta : contaAntiga;

		List<SnapshotConta> snapshots = capturarSnapshots(contaAntiga, conta);
		if ("realizado".equalsIgnoreCase(situacaoAntiga) && contaParaEstorno != null) {
			contaParaEstorno.reverterEfeitos(valorAntigo, naturezaAntiga);
		}

		YearMonth compFinal = competencia != null ? competencia : YearMonth.from(dataPrevistaRealizacao);
		String novaSituacao = Registro.normalizarSituacao(situacao);
		String novaNatureza = natureza.trim().toLowerCase();
		BigDecimal novoValor = ContaBancaria.normalizarValorMonetario(valor);

		if ("realizado".equals(novaSituacao)) {
			conta.alterarSaldo(novoValor, novaNatureza);
		}
		conta.setPossuiMovimentacoes(true);
		if (mesmaContaPorId && contaAntiga != conta) {
			contaAntiga.setSaldo(conta.getSaldo());
			contaAntiga.setPossuiMovimentacoes(true);
		}

		existente.setValor(novoValor);
		existente.setNatureza(novaNatureza);
		existente.setSituacao(novaSituacao);
		existente.setDataPrevistaRealizacao(dataPrevistaRealizacao);
		existente.setCompetencia(compFinal);
		existente.setHorario(horario);
		existente.setDescricao(descricao);
		existente.setConta(conta);

		try {
			repositorio.atualizarRegistroComSaldo(existente, mesmaContaPorId ? conta : contaAntiga, conta);
		} catch (RuntimeException e) {
			restaurarSnapshots(snapshots);
			throw e;
		}
		if (telaEditarRegistro != null) {
			telaEditarRegistro.exibirMensagemConfirmacao();
		}
		return true;
	}

	/**
	 * Edita transferência interna do mês corrente revertendo e reaplicando ambos os saldos atomicamente (RF4.11, RF4.36).
	 */
	public boolean editarTransferenciaInterna(int idTransferencia, BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		LancamentoFinanceiro encontrado = buscarLancamento(idTransferencia);
		if (!(encontrado instanceof TransferenciaInterna existente)) {
			notificarErroEdicaoTransferencia("Transferência interna não encontrada.");
			return false;
		}
		if (!LancamentoFinanceiro.ehMesCorrente(existente.getCompetencia())) {
			notificarErroEdicaoTransferencia("Somente transferências internas do mês corrente podem ser alteradas.");
			return false;
		}

		if (!validarInformacoes(valor, dataDeRealizacao, contaOrigem, contaDestino)) {
			notificarErroEdicaoTransferencia(obterErroValidacaoTransferencia(valor, dataDeRealizacao, contaOrigem, contaDestino));
			return false;
		}

		ContaBancaria origemAntiga = existente.getContaOrigem();
		ContaBancaria destinoAntigo = existente.getContaDestino();
		BigDecimal valorAnterior = existente.getValor();

		List<SnapshotConta> snapshots = capturarSnapshots(origemAntiga, destinoAntigo, contaOrigem, contaDestino);

		// Unifica referências que representam o mesmo identificador de conta para não perder estornos (CT-S2-033)
		ContaBancaria origemEstorno = resolverInstanciaCanonica(origemAntiga, contaOrigem, contaDestino);
		ContaBancaria destinoEstorno = resolverInstanciaCanonica(destinoAntigo, contaOrigem, contaDestino);

		reverterEfeitosTransferencia(origemEstorno, destinoEstorno, valorAnterior);

		BigDecimal novoValor = ContaBancaria.normalizarValorMonetario(valor);
		contaOrigem.diminuirSaldo(novoValor);
		contaDestino.aumentarSaldo(novoValor);
		contaOrigem.setPossuiMovimentacoes(true);
		contaDestino.setPossuiMovimentacoes(true);

		sincronizarInstanciaEspelho(origemAntiga, origemEstorno);
		sincronizarInstanciaEspelho(destinoAntigo, destinoEstorno);

		existente.setValor(novoValor);
		existente.setDataDeRealizacao(dataDeRealizacao);
		existente.setContaOrigem(contaOrigem);
		existente.setContaDestino(contaDestino);

		try {
			repositorio.atualizarTransferenciaAtomica(existente, origemEstorno, destinoEstorno);
		} catch (RuntimeException e) {
			restaurarSnapshots(snapshots);
			throw e;
		}
		if (telaEditarTransferencia != null) {
			telaEditarTransferencia.exibirMensagemConfirmacao();
		}
		return true;
	}

	public void reverterEfeitos(ContaBancaria contaOrigem, ContaBancaria contaDestino, BigDecimal valorAnterior) {
		reverterEfeitosTransferencia(contaOrigem, contaDestino, valorAnterior);
	}

	private void reverterEfeitosTransferencia(ContaBancaria contaOrigem, ContaBancaria contaDestino, BigDecimal valorAnterior) {
		if (valorAnterior == null) {
			return;
		}
		if (contaOrigem != null) {
			contaOrigem.aumentarSaldo(valorAnterior);
		}
		if (contaDestino != null) {
			contaDestino.diminuirSaldo(valorAnterior);
		}
	}

	/**
	 * Seleciona lançamento para confirmação de exclusão (Seção 3.1.4).
	 */
	public void selecionarLancamentoFinanceiro(int idLancamento) {
		LancamentoFinanceiro lancamento = buscarLancamento(idLancamento);
		if (telaLancamentosFinanceiros != null) {
			if (lancamento != null) {
				telaLancamentosFinanceiros.exibirMensagemConfirmacao(lancamento);
			} else {
				telaLancamentosFinanceiros.exibirMensagemErro("Lançamento financeiro não encontrado.");
			}
		}
	}

	/**
	 * Exclui lançamento financeiro do mês corrente e reverte seus efeitos nos saldos atomicamente (RF4.15, RF4.36).
	 */
	public boolean excluirLancamentoFinanceiro(int idLancamento) {
		LancamentoFinanceiro encontrado = buscarLancamento(idLancamento);
		if (encontrado == null) {
			notificarErroTelaPrincipal("Lançamento financeiro não encontrado.");
			return false;
		}
		if (encontrado instanceof CompraEmCartao) {
			notificarErroTelaPrincipal("Compras em cartão possuem fluxo próprio de cancelamento integral.");
			return false;
		}
		if (!LancamentoFinanceiro.ehMesCorrente(encontrado.getCompetencia())) {
			notificarErroTelaPrincipal("Somente lançamentos do mês corrente podem ser excluídos.");
			return false;
		}
		if ("cancelado".equalsIgnoreCase(encontrado.getSituacao())) {
			notificarErroTelaPrincipal("Lançamentos cancelados não podem ser excluídos e permanecem apenas para consulta.");
			return false;
		}

		if (encontrado instanceof Registro reg) {
			ContaBancaria conta = reg.getConta();
			List<SnapshotConta> snapshots = capturarSnapshots(conta);
			try {
				if ("realizado".equalsIgnoreCase(reg.getSituacao()) && conta != null) {
					conta.reverterEfeitos(reg.getValor(), reg.getNatureza());
					LancamentoFinanceiro.removerLancamentoFinanceiro(idLancamento, repositorio, conta);
				} else {
					LancamentoFinanceiro.removerLancamentoFinanceiro(idLancamento, repositorio);
				}
			} catch (RuntimeException e) {
				restaurarSnapshots(snapshots);
				throw e;
			}
			if (telaLancamentosFinanceiros != null) {
				telaLancamentosFinanceiros.atualizarVisualizacao(conta);
			}
			return true;
		}

		if (encontrado instanceof TransferenciaInterna trans) {
			ContaBancaria origem = trans.getContaOrigem();
			ContaBancaria destino = trans.getContaDestino();
			List<SnapshotConta> snapshots = capturarSnapshots(origem, destino);
			try {
				reverterEfeitosTransferencia(origem, destino, trans.getValor());
				LancamentoFinanceiro.removerLancamentoFinanceiro(idLancamento, repositorio, origem, destino);
			} catch (RuntimeException e) {
				restaurarSnapshots(snapshots);
				throw e;
			}
			if (telaLancamentosFinanceiros != null) {
				telaLancamentosFinanceiros.atualizarVisualizacao(origem);
			}
			return true;
		}

		return false;
	}

	/**
	 * Seleciona previsão pendente para solicitar confirmação ao usuário (Seção 3.1.4).
	 */
	public void selecionarPrevisaoPendente(LancamentoFinanceiro previsao) {
		if (telaLancamentosFinanceiros == null) {
			return;
		}
		if (previsao == null || !"previsto".equalsIgnoreCase(previsao.getSituacao())) {
			telaLancamentosFinanceiros.exibirMensagemErro("Selecione um lançamento com situação prevista.");
			return;
		}
		telaLancamentosFinanceiros.exibirMensagemConfirmacao(previsao);
	}

	public boolean validarInformacoes(BigDecimal valorDeRealizacao, LocalDate dataDeRealizacao, ContaBancaria conta) {
		return obterErroValidacaoConfirmacaoPrevisao(valorDeRealizacao, dataDeRealizacao, conta) == null;
	}

	/**
	 * Confirma uma previsão pendente do mês corrente ou histórica (RF4.12, RF4.20, RF4.21, RN27).
	 */
	public boolean confirmarPrevisao(int idPrevisao, BigDecimal valorDeRealizacao, LocalDate dataDeRealizacao) {
		LancamentoFinanceiro encontrado = buscarLancamento(idPrevisao);
		if (!(encontrado instanceof Registro previsao)) {
			notificarErroTelaPrincipal("Previsão pendente não encontrada.");
			return false;
		}
		if (!"previsto".equalsIgnoreCase(previsao.getSituacao())) {
			notificarErroTelaPrincipal("Somente lançamentos previstos podem ser confirmados.");
			return false;
		}

		ContaBancaria conta = previsao.getConta();
		if (!validarInformacoes(valorDeRealizacao, dataDeRealizacao, conta)) {
			notificarErroTelaPrincipal(obterErroValidacaoConfirmacaoPrevisao(valorDeRealizacao, dataDeRealizacao, conta));
			return false;
		}

		if (previsao.getCompetencia() != null && previsao.getCompetencia().isAfter(YearMonth.now())) {
			notificarErroTelaPrincipal("Não é possível confirmar uma previsão de mês futuro. Aguarde o mês correspondente.");
			return false;
		}

		boolean mesCorrente = LancamentoFinanceiro.ehMesCorrente(previsao.getCompetencia());
		List<SnapshotConta> snapshots = capturarSnapshots(conta);
		if (mesCorrente) {
			previsao.confirmarRealizacao(valorDeRealizacao, dataDeRealizacao);
			conta.alterarSaldo(previsao.getValor(), previsao.getNatureza());
			conta.setPossuiMovimentacoes(true);
			try {
				repositorio.confirmarPrevisaoNoMesCorrenteAtomica(previsao, conta);
			} catch (RuntimeException e) {
				restaurarSnapshots(snapshots);
				throw e;
			}
		} else {
			if (repositorio.existeRealizadoVinculado(previsao.getIdentificador())) {
				notificarErroTelaPrincipal("Esta previsão histórica já foi confirmada anteriormente.");
				return false;
			}
			Registro realizado = previsao.criarRealizadoVinculado(valorDeRealizacao, dataDeRealizacao);
			conta.alterarSaldo(realizado.getValor(), realizado.getNatureza());
			conta.setPossuiMovimentacoes(true);
			try {
				repositorio.confirmarPrevisaoHistoricaAtomica(realizado, conta);
			} catch (RuntimeException e) {
				restaurarSnapshots(snapshots);
				throw e;
			}
		}

		if (telaLancamentosFinanceiros != null) {
			telaLancamentosFinanceiros.atualizarVisualizacao(conta);
		}
		return true;
	}

	private String obterErroValidacaoCamposRegistro(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, String descricao) {
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor informado deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (natureza == null || (!"receita".equalsIgnoreCase(natureza.trim()) && !"despesa".equalsIgnoreCase(natureza.trim()))) {
			return "A natureza do lançamento deve ser receita ou despesa.";
		}
		String sitNormalizada = Registro.normalizarSituacao(situacao);
		if (sitNormalizada == null || (!"previsto".equals(sitNormalizada) && !"realizado".equals(sitNormalizada))) {
			return "A situação do lançamento deve ser prevista ou realizada.";
		}
		if (dataPrevistaRealizacao == null) {
			return "Informe a data do lançamento.";
		}
		if ("realizado".equals(sitNormalizada)) {
			if (!YearMonth.from(dataPrevistaRealizacao).equals(YearMonth.now())) {
				return "A data de realização deve pertencer ao mês corrente.";
			}
			if (dataPrevistaRealizacao.isAfter(LocalDate.now())) {
				return "A data de realização não pode ser futura.";
			}
		} else {
			if (dataPrevistaRealizacao.isBefore(LocalDate.now())) {
				return "A data do lançamento previsto não pode ser anterior à data atual.";
			}
		}
		if (competencia != null && !competencia.equals(YearMonth.from(dataPrevistaRealizacao))) {
			return "A competência deve corresponder ao mês e ano da data informada.";
		}
		if (!LancamentoFinanceiro.validarDescricao(descricao)) {
			return "A descrição deve conter no máximo 150 caracteres.";
		}
		return null;
	}

	public String obterErroValidacaoRegistro(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, String descricao, ContaBancaria conta) {
		String erroCampos = obterErroValidacaoCamposRegistro(valor, natureza, situacao, dataPrevistaRealizacao, competencia, descricao);
		if (erroCampos != null) {
			return erroCampos;
		}
		if (conta == null) {
			return "Selecione uma conta bancária para associar ao lançamento.";
		}
		if (!isContaAtiva(conta)) {
			return "A conta bancária selecionada está inativa.";
		}
		LocalDate dataRef = converterData(conta.getDataDeReferencia());
		if (dataRef != null && dataPrevistaRealizacao.isBefore(dataRef)) {
			return "A data do lançamento não pode ser anterior à data de referência da conta.";
		}
		return null;
	}

	public String obterErroValidacaoTransferencia(BigDecimal valor, LocalDate dataDeRealizacao,
			ContaBancaria contaOrigem, ContaBancaria contaDestino) {
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor da transferência deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (contaOrigem == null) {
			return "Selecione a conta de origem da transferência.";
		}
		if (contaDestino == null) {
			return "Selecione a conta de destino da transferência.";
		}
		if (!isContaAtiva(contaOrigem) || !isContaAtiva(contaDestino)) {
			return "As contas de origem e destino da transferência devem estar ativas.";
		}
		if (saoMesmaConta(contaOrigem, contaDestino)) {
			return "A conta de origem e a conta de destino devem ser distintas.";
		}
		if (dataDeRealizacao == null) {
			return "Informe a data da transferência.";
		}
		if (!YearMonth.from(dataDeRealizacao).equals(YearMonth.now()) || dataDeRealizacao.isAfter(LocalDate.now())) {
			return "A data da transferência deve pertencer ao mês corrente e não pode ser futura.";
		}
		LocalDate refOrigem = converterData(contaOrigem.getDataDeReferencia());
		if (refOrigem != null && dataDeRealizacao.isBefore(refOrigem)) {
			return "A data da transferência não pode ser anterior à data de referência da conta de origem.";
		}
		LocalDate refDestino = converterData(contaDestino.getDataDeReferencia());
		if (refDestino != null && dataDeRealizacao.isBefore(refDestino)) {
			return "A data da transferência não pode ser anterior à data de referência da conta de destino.";
		}
		return null;
	}

	private String obterErroValidacaoCompraCartao(Cartao cartao, BigDecimal valor, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		if (cartao == null) {
			return "Selecione um cartão de crédito ativo.";
		}
		if (!cartao.isAtivo()) {
			return "O cartão selecionado está inativo.";
		}
		if (dataDaCompra == null || !YearMonth.from(dataDaCompra).equals(YearMonth.now()) || dataDaCompra.isAfter(LocalDate.now())) {
			return "A data da compra deve pertencer ao mês atual e não pode ser futura.";
		}
		if (!cartao.isValidoNaData(dataDaCompra)) {
			return "O cartão selecionado encontra-se vencido.";
		}
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor da compra deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (quantidadeDeParcelas < 1 || quantidadeDeParcelas > 120) {
			return "A quantidade de parcelas deve ser entre 1 e 120.";
		}
		BigDecimal minimoTotal = new BigDecimal("0.01").multiply(BigDecimal.valueOf(quantidadeDeParcelas));
		if (valor.compareTo(minimoTotal) < 0) {
			return "Cada parcela deve ter valor mínimo de R$ 0,01.";
		}
		if (valor.compareTo(cartao.getLimiteDisponivel()) > 0) {
			return "O valor total da compra ultrapassa o limite disponível do cartão.";
		}
		if (!LancamentoFinanceiro.validarDescricao(descricao)) {
			return "A descrição deve conter no máximo 150 caracteres.";
		}
		return null;
	}

	private String obterErroValidacaoConfirmacaoPrevisao(BigDecimal valor, LocalDate dataRealizacao, ContaBancaria conta) {
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor de realização deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (dataRealizacao == null || !YearMonth.from(dataRealizacao).equals(YearMonth.now()) || dataRealizacao.isAfter(LocalDate.now())) {
			return "A data de realização deve pertencer ao mês corrente e não pode ser futura.";
		}
		if (conta == null || !isContaAtiva(conta)) {
			return "A conta bancária vinculada à previsão deve existir e estar ativa.";
		}
		LocalDate dataRef = converterData(conta.getDataDeReferencia());
		if (dataRef != null && dataRealizacao.isBefore(dataRef)) {
			return "A data de realização não pode ser anterior à data de referência da conta.";
		}
		return null;
	}

	private boolean isContaAtiva(ContaBancaria conta) {
		if (conta == null || conta.getStatus() == null) {
			return false;
		}
		String st = conta.getStatus().trim().toLowerCase();
		return "ativa".equals(st) || "ativo".equals(st);
	}

	private boolean saoMesmaConta(ContaBancaria a, ContaBancaria b) {
		if (a == b) {
			return true;
		}
		return a.getIdentificador() > 0 && a.getIdentificador() == b.getIdentificador();
	}

	private LocalDate converterData(Date data) {
		if (data == null) {
			return null;
		}
		return data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
	}

	private void sincronizarPrevisoesMesCorrente() {
		if (controladorRecorrencia != null) {
			controladorRecorrencia.gerarPrevisoesMesCorrente();
			return;
		}
		ControladorRecorrenciaMensal temp = new ControladorRecorrenciaMensal(null, repositorio);
		temp.setContasReferencia(obterContasConhecidas());
		temp.gerarPrevisoesMesCorrente();
	}

	private LancamentoFinanceiro buscarLancamento(int idLancamento) {
		if (idLancamento <= 0) {
			return null;
		}
		return LancamentoFinanceiro.buscarLancamentoFinanceiro(
				idLancamento, repositorio, obterContasConhecidas(), cartoesReferencia);
	}

	private List<ContaBancaria> obterContasConhecidas() {
		if (contasReferencia != null) {
			return contasReferencia;
		}
		PerfilDeUsuario ativo = Sessao.getInstancia().getPerfilAtivo();
		if (ativo != null) {
			return ativo.obterContas();
		}
		return Collections.emptyList();
	}

	private void notificarErroEdicaoRegistro(String mensagem) {
		if (telaEditarRegistro != null) {
			telaEditarRegistro.exibirMensagemErro(mensagem);
		}
	}

	private void notificarErroEdicaoTransferencia(String mensagem) {
		if (telaEditarTransferencia != null) {
			telaEditarTransferencia.exibirMensagemErro(mensagem);
		}
	}

	private void notificarErroTelaPrincipal(String mensagem) {
		if (telaLancamentosFinanceiros != null) {
			telaLancamentosFinanceiros.exibirMensagemErro(mensagem);
		}
	}

	private record SnapshotConta(ContaBancaria conta, BigDecimal saldo, boolean possuiMovimentacoes) {
		void restaurar() {
			conta.setSaldo(saldo);
			conta.setPossuiMovimentacoes(possuiMovimentacoes);
		}
	}

	private List<SnapshotConta> capturarSnapshots(ContaBancaria... contas) {
		List<SnapshotConta> snapshots = new ArrayList<>();
		if (contas == null) {
			return snapshots;
		}
		for (ContaBancaria c : contas) {
			if (c != null && snapshots.stream().noneMatch(s -> s.conta() == c)) {
				snapshots.add(new SnapshotConta(c, c.getSaldo(), c.possuiMovimentacoes()));
			}
		}
		return snapshots;
	}

	private void restaurarSnapshots(List<SnapshotConta> snapshots) {
		if (snapshots == null) {
			return;
		}
		for (SnapshotConta s : snapshots) {
			s.restaurar();
		}
	}

	private ContaBancaria resolverInstanciaCanonica(ContaBancaria alvo, ContaBancaria... preferenciais) {
		if (alvo == null || alvo.getIdentificador() <= 0 || preferenciais == null) {
			return alvo;
		}
		for (ContaBancaria pref : preferenciais) {
			if (pref != null && pref.getIdentificador() == alvo.getIdentificador()) {
				return pref;
			}
		}
		return alvo;
	}

	private void sincronizarInstanciaEspelho(ContaBancaria original, ContaBancaria canonica) {
		if (original != null && canonica != null && original != canonica) {
			original.setSaldo(canonica.getSaldo());
			original.setPossuiMovimentacoes(canonica.possuiMovimentacoes());
		}
	}

}
