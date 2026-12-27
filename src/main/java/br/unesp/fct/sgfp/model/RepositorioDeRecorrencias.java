package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Repositório SQLite para persistência de regras de recorrência mensal (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): repositório criado para cumprir RNF3.1 (preservação pós-reinício),
 * omitido no DCD 3.1.4.
 */
public class RepositorioDeRecorrencias {

	public RepositorioDeRecorrencias() {
		FabricaConexao.inicializarBanco();
	}

	public RecorrenciaMensal salvarRecorrencia(RecorrenciaMensal recorrencia) {
		if (recorrencia == null) {
			return null;
		}
		String sql = "INSERT INTO recorrencia (natureza, valor, descricao, conta_id, data_inicio, dia_repeticao, status) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
			stmt.setString(1, recorrencia.getNatureza());
			stmt.setString(2, recorrencia.getValor().toPlainString());
			if (recorrencia.getDescricao() != null) {
				stmt.setString(3, recorrencia.getDescricao());
			} else {
				stmt.setNull(3, Types.VARCHAR);
			}
			stmt.setInt(4, recorrencia.getConta() != null ? recorrencia.getConta().getIdentificador() : 0);
			stmt.setString(5, recorrencia.getDataInicial().toString());
			stmt.setInt(6, recorrencia.getDiaDeRepeticao());
			stmt.setString(7, recorrencia.getStatus());

			stmt.executeUpdate();
			try (ResultSet keys = stmt.getGeneratedKeys()) {
				if (keys.next()) {
					recorrencia.setIdentificador(keys.getInt(1));
				}
			}
			return recorrencia;
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao salvar recorrência mensal no SQLite: " + e.getMessage(), e);
		}
	}

	public void atualizarRecorrencia(RecorrenciaMensal recorrencia) {
		if (recorrencia == null || recorrencia.getIdentificador() <= 0) {
			return;
		}
		String sql = "UPDATE recorrencia SET valor = ?, descricao = ?, dia_repeticao = ?, status = ? WHERE id = ?";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, recorrencia.getValor().toPlainString());
			if (recorrencia.getDescricao() != null) {
				stmt.setString(2, recorrencia.getDescricao());
			} else {
				stmt.setNull(2, Types.VARCHAR);
			}
			stmt.setInt(3, recorrencia.getDiaDeRepeticao());
			stmt.setString(4, recorrencia.getStatus());
			stmt.setInt(5, recorrencia.getIdentificador());
			stmt.executeUpdate();
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao atualizar recorrência mensal no SQLite: " + e.getMessage(), e);
		}
	}

	public void atualizarStatus(int idRecorrencia, String status) {
		if (idRecorrencia <= 0 || status == null) {
			return;
		}
		String sql = "UPDATE recorrencia SET status = ? WHERE id = ?";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, status.trim().toLowerCase());
			stmt.setInt(2, idRecorrencia);
			stmt.executeUpdate();
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao atualizar status da recorrência no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Atualiza a regra da recorrência e sua previsão pendente no mês corrente dentro de uma única transação SQLite (RF4.13, RNF4.3).
	 */
	public void editarRecorrenciaEPrevisaoAtomica(RecorrenciaMensal recorrencia, java.time.YearMonth competenciaAlvo,
			BigDecimal novoValor, String novaDescricao, LocalDate novaDataPrevisao) {
		if (recorrencia == null || recorrencia.getIdentificador() <= 0) {
			return;
		}
		String sqlRec = "UPDATE recorrencia SET valor = ?, descricao = ?, dia_repeticao = ?, status = ? WHERE id = ?";
		String sqlLanc = "UPDATE lancamento SET valor = ?, descricao = ?, data_evento = ? "
				+ "WHERE recorrencia_id = ? AND competencia = ? AND previsao_origem_id IS NULL AND LOWER(situacao) = 'previsto'";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmtRec = conn.prepareStatement(sqlRec);
				 PreparedStatement stmtLanc = conn.prepareStatement(sqlLanc)) {
				stmtRec.setString(1, novoValor.toPlainString());
				if (novaDescricao != null) {
					stmtRec.setString(2, novaDescricao);
				} else {
					stmtRec.setNull(2, Types.VARCHAR);
				}
				stmtRec.setInt(3, recorrencia.getDiaDeRepeticao());
				stmtRec.setString(4, recorrencia.getStatus());
				stmtRec.setInt(5, recorrencia.getIdentificador());
				stmtRec.executeUpdate();

				if (competenciaAlvo != null && novaDataPrevisao != null) {
					stmtLanc.setString(1, novoValor.toPlainString());
					if (novaDescricao != null) {
						stmtLanc.setString(2, novaDescricao);
					} else {
						stmtLanc.setNull(2, Types.VARCHAR);
					}
					stmtLanc.setString(3, novaDataPrevisao.toString());
					stmtLanc.setInt(4, recorrencia.getIdentificador());
					stmtLanc.setString(5, competenciaAlvo.toString());
					stmtLanc.executeUpdate();
				}
				conn.commit();
			} catch (SQLException e) {
				conn.rollback();
				throw e;
			} finally {
				conn.setAutoCommit(true);
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao editar recorrência e previsão atomicamente: " + e.getMessage(), e);
		}
	}

	/**
	 * Encerra a recorrência e cancela logicamente sua previsão pendente no mês corrente em única transação SQLite (RF4.14, RNF4.3).
	 */
	public void encerrarRecorrenciaECancelarPrevisaoAtomica(int idRecorrencia, java.time.YearMonth competenciaAlvo) {
		if (idRecorrencia <= 0) {
			return;
		}
		String sqlRec = "UPDATE recorrencia SET status = 'encerrada' WHERE id = ?";
		String sqlLanc = "UPDATE lancamento SET situacao = 'cancelado' "
				+ "WHERE recorrencia_id = ? AND competencia = ? AND previsao_origem_id IS NULL AND LOWER(situacao) = 'previsto'";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmtRec = conn.prepareStatement(sqlRec);
				 PreparedStatement stmtLanc = conn.prepareStatement(sqlLanc)) {
				stmtRec.setInt(1, idRecorrencia);
				stmtRec.executeUpdate();

				if (competenciaAlvo != null) {
					stmtLanc.setInt(1, idRecorrencia);
					stmtLanc.setString(2, competenciaAlvo.toString());
					stmtLanc.executeUpdate();
				}
				conn.commit();
			} catch (SQLException e) {
				conn.rollback();
				throw e;
			} finally {
				conn.setAutoCommit(true);
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao encerrar recorrência atomicamente: " + e.getMessage(), e);
		}
	}

	public ArrayList<RecorrenciaMensal> obterRecorrencias(List<ContaBancaria> contasConhecidas) {
		return listarPorSql("SELECT * FROM recorrencia ORDER BY id ASC", contasConhecidas);
	}

	public ArrayList<RecorrenciaMensal> obterRecorrenciasAtivas(List<ContaBancaria> contasConhecidas) {
		return listarPorSql("SELECT * FROM recorrencia WHERE LOWER(status) = 'ativa' ORDER BY id ASC", contasConhecidas);
	}

	public RecorrenciaMensal buscarPorId(int id, List<ContaBancaria> contasConhecidas) {
		if (id <= 0) {
			return null;
		}
		String sql = "SELECT * FROM recorrencia WHERE id = ?";
		List<ContaBancaria> contas = resolverContas(contasConhecidas);

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return mapearRecorrencia(rs, contas);
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao buscar recorrência por id: " + e.getMessage(), e);
		}
		return null;
	}

	private ArrayList<RecorrenciaMensal> listarPorSql(String sql, List<ContaBancaria> contasConhecidas) {
		ArrayList<RecorrenciaMensal> lista = new ArrayList<>();
		List<ContaBancaria> contas = resolverContas(contasConhecidas);

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql);
			 ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				lista.add(mapearRecorrencia(rs, contas));
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao listar recorrências mensais: " + e.getMessage(), e);
		}
		return lista;
	}

	private RecorrenciaMensal mapearRecorrencia(ResultSet rs, List<ContaBancaria> contas) throws SQLException {
		int id = rs.getInt("id");
		String natureza = rs.getString("natureza");
		BigDecimal valor = new BigDecimal(rs.getString("valor"));
		String descricao = rs.getString("descricao");
		int contaId = rs.getInt("conta_id");
		LocalDate dataInicio = LocalDate.parse(rs.getString("data_inicio"));
		int diaRepeticao = rs.getInt("dia_repeticao");
		String status = rs.getString("status");

		ContaBancaria conta = localizarConta(contas, contaId);
		RecorrenciaMensal rec = new RecorrenciaMensal(natureza, valor, conta, dataInicio, diaRepeticao, descricao);
		rec.setIdentificador(id);
		rec.setStatus(status);
		return rec;
	}

	private List<ContaBancaria> resolverContas(List<ContaBancaria> contasConhecidas) {
		return contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();
	}

	private ContaBancaria localizarConta(List<ContaBancaria> contas, int contaId) {
		if (contas == null || contaId <= 0) {
			return null;
		}
		for (ContaBancaria c : contas) {
			if (c.getIdentificador() == contaId) {
				return c;
			}
		}
		return null;
	}

}
