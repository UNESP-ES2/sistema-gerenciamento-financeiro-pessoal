package br.unesp.fct.sgfp.model;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.Locale;

/**
 * Utilitário de proteção criptográfica de credenciais locais (senhas e respostas de segurança)
 * utilizando PBKDF2WithHmacSHA256 com salt aleatório por registro (RNF1.1).
 */
public final class SegurancaCredenciais {

	private static final String PREFIXO = "pbkdf2$";
	private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
	private static final int ITERACOES = 65536;
	private static final int TAMANHO_CHAVE_BITS = 256;
	private static final int TAMANHO_SALT_BYTES = 16;
	private static final SecureRandom RANDOM = new SecureRandom();

	private SegurancaCredenciais() {
	}

	/**
	 * Gera um hash salgado no formato {@code pbkdf2$<saltBase64>$<hashBase64>}.
	 */
	public static String gerarHash(String segredo) {
		if (segredo == null) {
			return null;
		}
		byte[] salt = new byte[TAMANHO_SALT_BYTES];
		RANDOM.nextBytes(salt);
		byte[] hash = derivarChave(segredo.toCharArray(), salt);
		return PREFIXO
				+ Base64.getEncoder().encodeToString(salt)
				+ "$"
				+ Base64.getEncoder().encodeToString(hash);
	}

	/**
	 * Verifica um segredo em texto claro contra o valor armazenado no banco de dados.
	 * Suporta registros com prefixo {@code pbkdf2$} e mantém compatibilidade controlada
	 * para bases legadas anteriores à migração de hash.
	 */
	public static boolean verificar(String segredo, String armazenado) {
		if (segredo == null || armazenado == null || armazenado.isEmpty()) {
			return false;
		}
		if (!armazenado.startsWith(PREFIXO)) {
			return MessageDigest.isEqual(
					segredo.getBytes(java.nio.charset.StandardCharsets.UTF_8),
					armazenado.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		}
		String[] partes = armazenado.split("\\$");
		if (partes.length != 3) {
			return false;
		}
		try {
			byte[] salt = Base64.getDecoder().decode(partes[1]);
			byte[] hashEsperado = Base64.getDecoder().decode(partes[2]);
			byte[] hashCalculado = derivarChave(segredo.toCharArray(), salt);
			return MessageDigest.isEqual(hashEsperado, hashCalculado);
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	/**
	 * Normaliza a resposta de segurança (remove espaços nas extremidades e uniformiza caixa)
	 * antes de gerar ou verificar o hash.
	 */
	public static String normalizarRespostaSeguranca(String resposta) {
		if (resposta == null) {
			return "";
		}
		return resposta.trim().toLowerCase(Locale.ROOT);
	}

	private static byte[] derivarChave(char[] segredo, byte[] salt) {
		PBEKeySpec spec = new PBEKeySpec(segredo, salt, ITERACOES, TAMANHO_CHAVE_BITS);
		try {
			SecretKeyFactory skf = SecretKeyFactory.getInstance(ALGORITMO);
			return skf.generateSecret(spec).getEncoded();
		} catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
			throw new IllegalStateException("Falha ao derivar hash de credencial: " + e.getMessage(), e);
		} finally {
			spec.clearPassword();
		}
	}
}
