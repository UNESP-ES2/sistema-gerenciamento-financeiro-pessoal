package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.LancamentoFinanceiro;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.TransferenciaInterna;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * Consolidador imutável dos indicadores mensais do Dashboard e utilitários de formatação BRL (RF2.1.2, RF2.6, RNF2.1, RNF2.4, RNF4.1).
 * Implementado sem dependência de JavaFX Toolkit para permitir validação unitária headless.
 */
public class ResumoMensalDashboard {

	private static final Locale LOCALE_BR = new Locale("pt", "BR");
	private static final String[] MESES_PT = {
		"Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
		"Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
	};

	private final BigDecimal saldoTotalContas;
	private final BigDecimal receitasRealizadas;
	private final BigDecimal receitasPrevistas;
	private final BigDecimal despesasRealizadas;
	private final BigDecimal despesasPrevistas;
	private final BigDecimal totalTransferencias;
	private final int quantidadeTransferencias;
	private final YearMonth referencia;

	public ResumoMensalDashboard(BigDecimal saldoTotalContas, BigDecimal receitasRealizadas,
			BigDecimal receitasPrevistas, BigDecimal despesasRealizadas, BigDecimal despesasPrevistas,
			BigDecimal totalTransferencias, int quantidadeTransferencias, YearMonth referencia) {
		this.saldoTotalContas = normalizar(saldoTotalContas);
		this.receitasRealizadas = normalizar(receitasRealizadas);
		this.receitasPrevistas = normalizar(receitasPrevistas);
		this.despesasRealizadas = normalizar(despesasRealizadas);
		this.despesasPrevistas = normalizar(despesasPrevistas);
		this.totalTransferencias = normalizar(totalTransferencias);
		this.quantidadeTransferencias = quantidadeTransferencias;
		this.referencia = referencia != null ? referencia : YearMonth.now();
	}

	/**
	 * Calcula os totais consolidados do painel excluindo lançamentos cancelados e separando transferências (RF2.1.2, RF4.5.1, RN10, RN11).
	 */
	public static ResumoMensalDashboard calcular(List<ContaBancaria> contas,
			List<LancamentoFinanceiro> lancamentosMes, YearMonth referencia) {
		BigDecimal saldoTotal = zero();
		if (contas != null) {
			for (ContaBancaria conta : contas) {
				if (conta != null && conta.getSaldo() != null) {
					saldoTotal = saldoTotal.add(ContaBancaria.normalizarValorMonetario(conta.getSaldo()));
				}
			}
		}

		BigDecimal recRealizadas = zero();
		BigDecimal recPrevistas = zero();
		BigDecimal despRealizadas = zero();
		BigDecimal despPrevistas = zero();
		BigDecimal transfTotal = zero();
		int qtdTransf = 0;

		if (lancamentosMes != null) {
			for (LancamentoFinanceiro lancamento : lancamentosMes) {
				if (lancamento == null || lancamento.getValor() == null) {
					continue;
				}
				String situacao = Registro.normalizarSituacao(lancamento.getSituacao());
				if ("cancelado".equalsIgnoreCase(situacao)) {
					continue;
				}
				BigDecimal valor = ContaBancaria.normalizarValorMonetario(lancamento.getValor());
				if (lancamento instanceof TransferenciaInterna) {
					transfTotal = transfTotal.add(valor);
					qtdTransf++;
				} else if (lancamento instanceof Registro reg) {
					String natureza = reg.getNatureza() != null ? reg.getNatureza().trim().toLowerCase() : "";
					if ("receita".equals(natureza)) {
						if ("realizado".equals(situacao)) {
							recRealizadas = recRealizadas.add(valor);
						} else if ("previsto".equals(situacao)) {
							recPrevistas = recPrevistas.add(valor);
						}
					} else if ("despesa".equals(natureza)) {
						if ("realizado".equals(situacao)) {
							despRealizadas = despRealizadas.add(valor);
						} else if ("previsto".equals(situacao)) {
							despPrevistas = despPrevistas.add(valor);
						}
					}
				}
			}
		}

		return new ResumoMensalDashboard(saldoTotal, recRealizadas, recPrevistas,
				despRealizadas, despPrevistas, transfTotal, qtdTransf, referencia);
	}

	public static String formatarCompetencia(YearMonth ym) {
		YearMonth alvo = ym != null ? ym : YearMonth.now();
		return MESES_PT[alvo.getMonthValue() - 1] + "/" + alvo.getYear();
	}

	public static String formatarMoeda(BigDecimal valor) {
		NumberFormat nf = NumberFormat.getCurrencyInstance(LOCALE_BR);
		return nf.format(normalizar(valor));
	}

	/**
	 * Converte texto monetário em formatos brasileiro ("1.234,56") ou decimal ("1234.56") para BigDecimal (RNF4.1).
	 */
	public static BigDecimal parseValorMonetario(String texto) {
		if (texto == null) {
			return null;
		}
		String limpo = texto.replace("R$", "").replace("\u00A0", "").trim().replaceAll("\\s+", "");
		if (limpo.isEmpty()) {
			return null;
		}
		int idxVirgula = limpo.lastIndexOf(',');
		int idxPonto = limpo.lastIndexOf('.');
		if (idxVirgula >= 0 && idxPonto >= 0) {
			if (idxVirgula > idxPonto) {
				limpo = limpo.replace(".", "").replace(",", ".");
			} else {
				limpo = limpo.replace(",", "");
			}
		} else if (idxVirgula >= 0) {
			limpo = limpo.replace(",", ".");
		}
		try {
			return new BigDecimal(limpo);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/**
	 * Formata exibição inequívoca da conta bancária incluindo código identificador e modalidade (RF4.7.1, RF4.35.1).
	 */
	public static String formatarContaIdentificada(ContaBancaria conta) {
		if (conta == null) {
			return "Conta não informada";
		}
		String tipoFormatado = formatarModalidade(conta.getTipo());
		String prefixoId = conta.getIdentificador() > 0 ? "#" + conta.getIdentificador() + " - " : "";
		return prefixoId + conta.getNomeDaContaBancaria() + " (" + tipoFormatado + ")";
	}

	public static String formatarModalidade(String tipo) {
		if (tipo == null) {
			return "Conta";
		}
		if ("conta corrente".equalsIgnoreCase(tipo)) {
			return "Conta Corrente";
		}
		if ("poupanca".equalsIgnoreCase(tipo) || "poupança".equalsIgnoreCase(tipo)) {
			return "Poupança";
		}
		if ("carteira de dinheiro".equalsIgnoreCase(tipo)) {
			return "Carteira de Dinheiro";
		}
		return tipo;
	}

	private static BigDecimal zero() {
		return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
	}

	private static BigDecimal normalizar(BigDecimal v) {
		return v != null ? ContaBancaria.normalizarValorMonetario(v) : zero();
	}

	public BigDecimal getSaldoTotalContas() {
		return saldoTotalContas;
	}

	public BigDecimal getReceitasRealizadas() {
		return receitasRealizadas;
	}

	public BigDecimal getReceitasPrevistas() {
		return receitasPrevistas;
	}

	public BigDecimal getDespesasRealizadas() {
		return despesasRealizadas;
	}

	public BigDecimal getDespesasPrevistas() {
		return despesasPrevistas;
	}

	public BigDecimal getTotalTransferencias() {
		return totalTransferencias;
	}

	public int getQuantidadeTransferencias() {
		return quantidadeTransferencias;
	}

	public YearMonth getReferencia() {
		return referencia;
	}

}
