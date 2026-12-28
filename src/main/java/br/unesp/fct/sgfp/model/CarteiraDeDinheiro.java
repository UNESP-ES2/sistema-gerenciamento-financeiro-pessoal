package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Classe CarteiraDeDinheiro derivada do Astah (DCD).
 * DESVIO DCD (Astah Sprint 2): saldo em BigDecimal para cumprir RNF4.1.
 */
public class CarteiraDeDinheiro extends ContaBancaria {

	public CarteiraDeDinheiro() {
	}

	public CarteiraDeDinheiro(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		BigDecimal valorNormalizado = ContaBancaria.normalizarValorMonetario(saldo);
		setNomeDaContaBancaria(nomeDaContaBancaria);
		setTipo(tipo);
		setSaldo(valorNormalizado);
		setSaldoInicial(valorNormalizado);
		setDataDeReferencia(dataDeReferencia);
		setStatus("ativo");
	}

	/**
	 * Fábrica polimórfica para criação e inicialização de Carteira de Dinheiro (RF3.1, RN02).
	 */
	public static CarteiraDeDinheiro criar(String nomeDaContaBancaria, String tipo, BigDecimal saldo, Date dataDeReferencia) {
		return new CarteiraDeDinheiro(nomeDaContaBancaria, tipo, saldo, dataDeReferencia);
	}

	public CarteiraDeDinheiro criar() {
		return new CarteiraDeDinheiro();
	}

}
