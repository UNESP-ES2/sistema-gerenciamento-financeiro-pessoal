package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.Registro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;

/**
 * Tela de cadastro de receita ou despesa em conta bancária derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarLancamentoFinanceiroComum {

	private ControladorLancamentoFinanceiro controlador;
	private boolean exibida;
	private boolean confirmado;
	private String mensagemErro;
	private Registro ultimoRegistro;

	public TelaRegistrarLancamentoFinanceiroComum() {
	}

	public TelaRegistrarLancamentoFinanceiroComum(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaComum(this);
		}
	}

	public void exibir() {
		this.exibida = true;
	}

	public boolean isExibida() {
		return exibida;
	}

	public boolean isConfirmado() {
		return confirmado;
	}

	public String getMensagemErro() {
		return mensagemErro;
	}

	public Registro getUltimoRegistro() {
		return ultimoRegistro;
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
	}

	public void exibirMensagemConfirmacao(Registro registro) {
		this.confirmado = true;
		this.mensagemErro = null;
		this.ultimoRegistro = registro;
	}

	public Registro botaoRegistrarLancamentoFinanceiro(BigDecimal valor, String natureza, String situacao,
			LocalDate dataPrevistaRealizacao, YearMonth competencia, LocalTime horario,
			String descricao, ContaBancaria conta) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.setTelaComum(this);
		return controlador.registrarLancamentoFinanceiro(valor, natureza, situacao, dataPrevistaRealizacao,
				competencia, horario, descricao, conta);
	}

}
