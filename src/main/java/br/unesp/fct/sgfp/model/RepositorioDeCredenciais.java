package br.unesp.fct.sgfp.model;

import br.unesp.fct.sgfp.view.TelaAutenticacaoPerfil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Repositório de credenciais e persistência do perfil local no banco SQLite.
 * Armazena senha e resposta de segurança com hash PBKDF2 salgado (RNF1.1).
 */
public class RepositorioDeCredenciais {

	public RepositorioDeCredenciais() {
		FabricaConexao.inicializarBanco();
	}

	/**
	 * Cria o perfil local inicial no SQLite caso não exista outro (RF1.1 e RF1.2).
	 */
	public boolean criarPerfil(String nome, String senha) {
		return criarPerfil(nome, senha, null, null);
	}

	/**
	 * Cria o perfil local inicial com pergunta e resposta de segurança para recuperação segura (RF1.1, RF1.8, RNF1.1).
	 */
	public boolean criarPerfil(String nome, String senha, String perguntaSeguranca, String respostaSeguranca) {
		boolean jaExistePerfil = verificarExistenciaPerfil();

		if (jaExistePerfil) {
			new TelaAutenticacaoPerfil().iniciarAutenticacao();
			return false;
		}

		return salvarCredenciais(nome, senha, perguntaSeguranca, respostaSeguranca);
	}

	/**
	 * Verifica se já existe um perfil cadastrado nesta base SQLite (RF1.2).
	 */
	public boolean verificarExistenciaPerfil() {
		String sql = "SELECT COUNT(*) FROM perfil";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql);
			 ResultSet rs = stmt.executeQuery()) {
			if (rs.next()) {
				return rs.getInt(1) > 0;
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao verificar existência de perfil: " + e.getMessage(), e);
		}
		return false;
	}

	/**
	 * Persiste credenciais (nome e senha com hash) do perfil único preservando a pergunta/resposta de segurança (RF1.1, RF1.6).
	 */
	public boolean salvarCredenciais(String nome, String senha) {
		boolean jaExistePerfil = verificarExistenciaPerfil();
		String senhaProtegida = SegurancaCredenciais.gerarHash(senha);
		String sql = jaExistePerfil
				? "UPDATE perfil SET nome = ?, senha = ?"
				: "INSERT INTO perfil (nome, senha) VALUES (?, ?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, nome);
			stmt.setString(2, senhaProtegida);
			return stmt.executeUpdate() > 0;
		} catch (SQLException e) {
			return false;
		}
	}

	/**
	 * Persiste nome, senha com hash e pergunta/resposta de segurança protegida (RF1.1, RF1.8, RNF1.1).
	 */
	public boolean salvarCredenciais(String nome, String senha, String perguntaSeguranca, String respostaSeguranca) {
		boolean jaExistePerfil = verificarExistenciaPerfil();
		String senhaProtegida = SegurancaCredenciais.gerarHash(senha);
		String perguntaNormalizada = perguntaSeguranca != null && !perguntaSeguranca.isBlank()
				? perguntaSeguranca.trim()
				: null;
		String respostaNormalizada = SegurancaCredenciais.normalizarRespostaSeguranca(respostaSeguranca);
		String respostaProtegida = respostaNormalizada.isEmpty()
				? null
				: SegurancaCredenciais.gerarHash(respostaNormalizada);

		String sql = jaExistePerfil
				? "UPDATE perfil SET nome = ?, senha = ?, pergunta_seguranca = ?, resposta_seguranca = ?"
				: "INSERT INTO perfil (nome, senha, pergunta_seguranca, resposta_seguranca) VALUES (?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, nome);
			stmt.setString(2, senhaProtegida);
			stmt.setString(3, perguntaNormalizada);
			stmt.setString(4, respostaProtegida);
			return stmt.executeUpdate() > 0;
		} catch (SQLException e) {
			return false;
		}
	}

	/**
	 * Verifica se o nome informado corresponde ao do perfil cadastrado.
	 */
	public boolean verificarNome(String nome) {
		String sql = "SELECT COUNT(*) FROM perfil WHERE nome = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, nome);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return rs.getInt(1) > 0;
				}
			}
		} catch (SQLException e) {
			return false;
		}
		return false;
	}

	/**
	 * Retorna a pergunta de segurança configurada no perfil (ou null se não houver).
	 */
	public String obterPerguntaSeguranca() {
		String sql = "SELECT pergunta_seguranca FROM perfil LIMIT 1";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql);
			 ResultSet rs = stmt.executeQuery()) {
			if (rs.next()) {
				return rs.getString("pergunta_seguranca");
			}
		} catch (SQLException e) {
			return null;
		}
		return null;
	}

	/**
	 * Verifica a titularidade do perfil na recuperação de senha comparando nome e resposta de segurança (RF1.8, RNF1.1).
	 */
	public boolean verificarIdentidadeRecuperacao(String nome, String respostaSeguranca) {
		if (nome == null || nome.isBlank() || respostaSeguranca == null || respostaSeguranca.isBlank()) {
			return false;
		}
		String sql = "SELECT resposta_seguranca FROM perfil WHERE nome = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, nome);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					String respostaHash = rs.getString("resposta_seguranca");
					if (respostaHash == null || respostaHash.isBlank()) {
						return false;
					}
					String normalizada = SegurancaCredenciais.normalizarRespostaSeguranca(respostaSeguranca);
					return SegurancaCredenciais.verificar(normalizada, respostaHash);
				}
			}
		} catch (SQLException e) {
			return false;
		}
		return false;
	}

	/**
	 * Atualiza apenas a senha do perfil cadastrado aplicando hash salgado (RF1.8, RNF1.1).
	 */
	public void salvarSenha(String senha) {
		String sql = "UPDATE perfil SET senha = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, SegurancaCredenciais.gerarHash(senha));
			stmt.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao atualizar senha: " + e.getMessage(), e);
		}
	}

	/**
	 * Valida o par de credenciais para autenticação comparando a senha com o hash armazenado (RF1.3.2, RF1.5, RNF1.1).
	 */
	public boolean verificarCredenciais(String nome, String senha) {
		if (nome == null || senha == null) {
			return false;
		}
		String sql = "SELECT senha FROM perfil WHERE nome = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, nome);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return SegurancaCredenciais.verificar(senha, rs.getString("senha"));
				}
			}
		} catch (SQLException e) {
			return false;
		}
		return false;
	}

}
