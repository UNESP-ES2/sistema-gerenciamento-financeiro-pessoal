package br.unesp.fct.sgfp.controller;

import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.RecorrenciaMensal;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.RepositorioDeRecorrencias;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.TelaRecorrenciasMensais;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Controlador GRASP para gerenciamento de recorrências mensais derivado do Astah (Seção 3.1.4).
 * Implementa listagem, cadastro, edição, encerramento e geração automática de previsões (RF4.8, RF4.9, RF4.13, RF4.14, RN12).
 * DESVIO DCD (Astah Sprint 2): corrige typo validarIInformacoes -> validarInformacoes, adota BigDecimal (RNF4.1)
 * e LocalDate para dataInicial.
 */
public class ControladorRecorrenciaMensal {

	private final RepositorioDeRecorrencias repositorioRecorrencias;
	private final RepositorioDeLancamentos repositorioLancamentos;
	private TelaRecorrenciasMensais telaRecorrenciasMensais;
	private List<ContaBancaria> contasReferencia;

	public ControladorRecorrenciaMensal() {
		this.repositorioRecorrencias = new RepositorioDeRecorrencias();
		this.repositorioLancamentos = new RepositorioDeLancamentos();
	}

	public ControladorRecorrenciaMensal(RepositorioDeRecorrencias repositorioRecorrencias,
			RepositorioDeLancamentos repositorioLancamentos) {
		this.repositorioRecorrencias = repositorioRecorrencias != null
				? repositorioRecorrencias
				: new RepositorioDeRecorrencias();
		this.repositorioLancamentos = repositorioLancamentos != null
				? repositorioLancamentos
				: new RepositorioDeLancamentos();
	}

	public void setTelaRecorrenciasMensais(TelaRecorrenciasMensais telaRecorrenciasMensais) {
		this.telaRecorrenciasMensais = telaRecorrenciasMensais;
	}

	public void setContasReferencia(List<ContaBancaria> contasReferencia) {
		this.contasReferencia = contasReferencia;
	}

	/**
	 * Carrega e exibe todas as recorrências cadastradas (Diagrama Acessar Gerenciamento de Recorrências).
	 */
	public ArrayList<RecorrenciaMensal> acessarGerenciamentoRecorrencias() {
		ArrayList<RecorrenciaMensal> recorrencias = RecorrenciaMensal.obterRecorrencias(
				repositorioRecorrencias, obterContasConhecidas());
		if (telaRecorrenciasMensais != null) {
			telaRecorrenciasMensais.exibirRecorrencias(recorrencias);
		}
		return recorrencias;
	}

	public boolean validarInformacoes(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao) {
		return validarInformacoes(natureza, valor, conta, dataInicial, diaRepeticao, null, LocalDate.now());
	}

	public boolean validarInformacoes(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao) {
		return validarInformacoes(natureza, valor, conta, dataInicial, diaRepeticao, descricao, LocalDate.now());
	}

	public boolean validarInformacoes(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao, LocalDate dataAtual) {
		return obterErroValidacaoCadastro(natureza, valor, conta, dataInicial, diaRepeticao, descricao, dataAtual) == null;
	}

	public boolean validarInformacoes(BigDecimal valor, int diaRepeticao) {
		return validarInformacoes(valor, diaRepeticao, null);
	}

	public boolean validarInformacoes(BigDecimal valor, int diaRepeticao, String descricao) {
		return obterErroValidacaoEdicao(valor, diaRepeticao, descricao) == null;
	}

	/**
	 * Cadastra recorrência exclusivamente mensal para receita/despesa em conta ativa e gera a previsão quando aplicável (RF4.8, RF4.26).
	 */
	public RecorrenciaMensal cadastrarRecorrencia(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao) {
		return cadastrarRecorrencia(natureza, valor, conta, dataInicial, diaRepeticao, descricao, LocalDate.now());
	}

	public RecorrenciaMensal cadastrarRecorrencia(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao, LocalDate dataReferenciaHoje) {
		LocalDate hoje = dataReferenciaHoje != null ? dataReferenciaHoje : LocalDate.now();
		if (!validarInformacoes(natureza, valor, conta, dataInicial, diaRepeticao, descricao, hoje)) {
			notificarErro(obterErroValidacaoCadastro(natureza, valor, conta, dataInicial, diaRepeticao, descricao, hoje));
			return null;
		}

		RecorrenciaMensal recorrencia = RecorrenciaMensal.criar(
				natureza, valor, conta, dataInicial, diaRepeticao, descricao, repositorioRecorrencias);
		LancamentoFinanceiro.criarPrevisaoMensal(recorrencia, hoje, repositorioLancamentos);

		if (telaRecorrenciasMensais != null) {
			telaRecorrenciasMensais.exibirMensagemConfirmacao();
		}
		return recorrencia;
	}

	/**
	 * Edita valor, descrição e dia de repetição da recorrência e atualiza somente a previsão pendente do mês corrente (RF4.13, RF4.25).
	 */
	public boolean editarRecorrencia(RecorrenciaMensal recorrencia, BigDecimal valor,
			String descricao, int diaRepeticao) {
		return editarRecorrencia(recorrencia, valor, descricao, diaRepeticao, YearMonth.now());
	}

	public boolean editarRecorrencia(RecorrenciaMensal recorrencia, BigDecimal valor,
			String descricao, int diaRepeticao, YearMonth mesCorrente) {
		if (recorrencia == null) {
			notificarErro("Selecione uma recorrência válida para editar.");
			return false;
		}
		if (!recorrencia.isAtiva()) {
			notificarErro("Não é possível editar uma recorrência já encerrada.");
			return false;
		}
		if (!validarInformacoes(valor, diaRepeticao, descricao)) {
			notificarErro(obterErroValidacaoEdicao(valor, diaRepeticao, descricao));
			return false;
		}

		YearMonth competenciaAlvo = mesCorrente != null ? mesCorrente : YearMonth.now();
		LocalDate novaDataPrevisao = RecorrenciaMensal.calcularDataNoMes(competenciaAlvo, diaRepeticao);

		String erroLimitesData = validarLimitesDataEdicaoRecorrencia(recorrencia, competenciaAlvo, novaDataPrevisao);
		if (erroLimitesData != null) {
			notificarErro(erroLimitesData);
			return false;
		}

		BigDecimal valorAnterior = recorrencia.getValor();
		String descricaoAnterior = recorrencia.getDescricao();
		int diaAnterior = recorrencia.getDiaDeRepeticao();

		BigDecimal valorNormalizado = ContaBancaria.normalizarValorMonetario(valor);
		String descNormalizada = descricao != null ? descricao.trim() : null;

		recorrencia.setValor(valorNormalizado);
		recorrencia.setDescricao(descNormalizada);
		recorrencia.setDiaDeRepeticao(diaRepeticao);

		try {
			repositorioRecorrencias.editarRecorrenciaEPrevisaoAtomica(
					recorrencia, competenciaAlvo, valorNormalizado, descNormalizada, novaDataPrevisao);
		} catch (RuntimeException e) {
			recorrencia.setValor(valorAnterior);
			recorrencia.setDescricao(descricaoAnterior);
			recorrencia.setDiaDeRepeticao(diaAnterior);
			throw e;
		}

		if (telaRecorrenciasMensais != null) {
			telaRecorrenciasMensais.exibirMensagemConfirmacao();
		}
		return true;
	}

	private String validarLimitesDataEdicaoRecorrencia(RecorrenciaMensal recorrencia, YearMonth competenciaAlvo,
			LocalDate novaDataPrevisao) {
		if (novaDataPrevisao == null) {
			return null;
		}
		Registro ocorrencia = repositorioLancamentos.buscarOcorrenciaRecorrenciaNoMes(
				recorrencia.getIdentificador(), competenciaAlvo, obterContasConhecidas());
		boolean possuiPrevisaoPendente = ocorrencia != null && "previsto".equalsIgnoreCase(ocorrencia.getSituacao());

		if (possuiPrevisaoPendente) {
			if (recorrencia.getDataInicial() != null && novaDataPrevisao.isBefore(recorrencia.getDataInicial())) {
				return "O dia de repetição informado resultaria em uma data anterior à data inicial da recorrência.";
			}
			if (recorrencia.getConta() != null && recorrencia.getConta().getDataDeReferencia() != null) {
				LocalDate dataRefConta = converterData(recorrencia.getConta().getDataDeReferencia());
				if (dataRefConta != null && novaDataPrevisao.isBefore(dataRefConta)) {
					return "O dia de repetição informado resultaria em uma data anterior à data de referência da conta.";
				}
			}
		}
		return null;
	}

	/**
	 * Encerra manualmente uma recorrência mensal, impedindo futuras gerações e cancelando previsão pendente do mês corrente (RF4.14, RF4.24).
	 */
	public boolean encerrarRecorrencia(RecorrenciaMensal recorrencia) {
		return encerrarRecorrencia(recorrencia, YearMonth.now());
	}

	public boolean encerrarRecorrencia(RecorrenciaMensal recorrencia, YearMonth mesCorrente) {
		if (recorrencia == null) {
			notificarErro("Selecione uma recorrência válida para encerrar.");
			return false;
		}
		if (!recorrencia.isAtiva()) {
			notificarErro("A recorrência selecionada já se encontra encerrada.");
			return false;
		}

		String statusAnterior = recorrencia.getStatus();
		YearMonth competenciaAlvo = mesCorrente != null ? mesCorrente : YearMonth.now();
		recorrencia.setStatus("encerrada");

		try {
			repositorioRecorrencias.encerrarRecorrenciaECancelarPrevisaoAtomica(
					recorrencia.getIdentificador(), competenciaAlvo);
		} catch (RuntimeException e) {
			recorrencia.setStatus(statusAnterior);
			throw e;
		}

		if (telaRecorrenciasMensais != null) {
			telaRecorrenciasMensais.exibirMensagemConfirmacao();
		}
		return true;
	}

	/**
	 * Gera de forma idempotente até uma previsão pendente por recorrência ativa no mês informado (RF4.9, RN12).
	 */
	public ArrayList<Registro> gerarPrevisoesMesCorrente() {
		return gerarPrevisoesMesCorrente(LocalDate.now());
	}

	public ArrayList<Registro> gerarPrevisoesMesCorrente(LocalDate dataReferencia) {
		LocalDate ref = dataReferencia != null ? dataReferencia : LocalDate.now();
		ArrayList<Registro> geradas = new ArrayList<>();
		ArrayList<RecorrenciaMensal> ativas = repositorioRecorrencias.obterRecorrenciasAtivas(obterContasConhecidas());
		for (RecorrenciaMensal rec : ativas) {
			Registro previsao = LancamentoFinanceiro.criarPrevisaoMensal(rec, ref, repositorioLancamentos);
			if (previsao != null) {
				geradas.add(previsao);
			}
		}
		return geradas;
	}

	private String obterErroValidacaoCadastro(String natureza, BigDecimal valor, ContaBancaria conta,
			LocalDate dataInicial, int diaRepeticao, String descricao, LocalDate dataAtual) {
		if (natureza == null || (!"receita".equalsIgnoreCase(natureza.trim())
				&& !"despesa".equalsIgnoreCase(natureza.trim()))) {
			return "A recorrência mensal aceita apenas natureza receita ou despesa.";
		}
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor da recorrência deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (conta == null || !isContaAtiva(conta)) {
			return "Selecione uma conta bancária ativa para associar à recorrência.";
		}
		LocalDate refAtual = dataAtual != null ? dataAtual : LocalDate.now();
		if (dataInicial == null || dataInicial.isBefore(refAtual)) {
			return "A data inicial da recorrência deve ser igual ou posterior à data atual.";
		}
		LocalDate dataRefConta = converterData(conta.getDataDeReferencia());
		if (dataRefConta != null && dataInicial.isBefore(dataRefConta)) {
			return "A data inicial da recorrência não pode ser anterior à data de referência da conta.";
		}
		if (diaRepeticao < 1 || diaRepeticao > 31) {
			return "O dia de repetição mensal deve estar entre 1 e 31.";
		}
		if (!LancamentoFinanceiro.validarDescricao(descricao)) {
			return "A descrição deve conter no máximo 150 caracteres.";
		}
		return null;
	}

	private String obterErroValidacaoEdicao(BigDecimal valor, int diaRepeticao, String descricao) {
		if (!LancamentoFinanceiro.validarValorMonetario(valor)) {
			return "O valor da recorrência deve ser maior que zero, com no máximo 12 dígitos inteiros e 2 casas decimais.";
		}
		if (diaRepeticao < 1 || diaRepeticao > 31) {
			return "O dia de repetição mensal deve estar entre 1 e 31.";
		}
		if (!LancamentoFinanceiro.validarDescricao(descricao)) {
			return "A descrição deve conter no máximo 150 caracteres.";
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

	private LocalDate converterData(Date data) {
		if (data == null) {
			return null;
		}
		if (data instanceof java.sql.Date sqlDate) {
			return sqlDate.toLocalDate();
		}
		return data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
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

	private void notificarErro(String mensagem) {
		if (telaRecorrenciasMensais != null) {
			telaRecorrenciasMensais.exibirMensagemErro(mensagem);
		}
	}

}
