package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.model.Cartao;
import br.unesp.fct.sgfp.model.CompraEmCartao;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tela de cadastro de compra em cartão de crédito derivada do Astah (Seção 3.1.4).
 */
public class TelaRegistrarCompraEmCartao {

	private ControladorLancamentoFinanceiro controlador;
	private boolean exibida;
	private boolean confirmado;
	private String mensagemErro;
	private CompraEmCartao ultimaCompra;

	public TelaRegistrarCompraEmCartao() {
	}

	public TelaRegistrarCompraEmCartao(ControladorLancamentoFinanceiro controlador) {
		this.controlador = controlador;
		if (this.controlador != null) {
			this.controlador.setTelaCompraCartao(this);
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

	public CompraEmCartao getUltimaCompra() {
		return ultimaCompra;
	}

	public void exibirMensagemErro(String mensagem) {
		this.confirmado = false;
		this.mensagemErro = mensagem;
	}

	public void exibirMensagemConfirmacao(CompraEmCartao compra) {
		this.confirmado = true;
		this.mensagemErro = null;
		this.ultimaCompra = compra;
	}

	public CompraEmCartao botaoRegistrarCompraEmCartao(Cartao cartao, BigDecimal valor, LocalDate dataDaCompra,
			int quantidadeDeParcelas, String descricao) {
		if (controlador == null) {
			controlador = new ControladorLancamentoFinanceiro();
		}
		controlador.setTelaCompraCartao(this);
		return controlador.registrarCompraEmCartao(cartao, valor, dataDaCompra, quantidadeDeParcelas, descricao);
	}

}
