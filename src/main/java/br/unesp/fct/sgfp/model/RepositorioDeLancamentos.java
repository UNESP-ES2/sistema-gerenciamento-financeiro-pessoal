package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Repositório SQLite para persistência atômica de lançamentos financeiros (Seção 3.1.4).
 * DESVIO DCD (Astah Sprint 2): repositório criado para cumprir RNF3.1 (preservação histórica pós-reinício)
 * e RF4.36 (atualização atômica de transferências e saldos), omitido no DCD 3.1.4.
 */
public class RepositorioDeLancamentos {

	public RepositorioDeLancamentos() {
		FabricaConexao.inicializarBanco();
	}

	/**
	 * Salva um Registro (receita ou despesa) e atualiza o saldo da conta vinculada na mesma transação (RF4.1, RF4.31).
	 */
	public Registro salvarRegistroComSaldo(Registro registro, ContaBancaria contaAtualizada) {
		if (registro == null) {
			return null;
		}
		String sql = "INSERT INTO lancamento (tipo_lancamento, valor, natureza, situacao, data_evento, competencia, horario, descricao, conta_id, previsao_origem_id, recorrencia_id) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				stmt.setString(1, "REGISTRO");
				stmt.setString(2, registro.getValor().toPlainString());
				stmt.setString(3, registro.getNatureza());
				stmt.setString(4, registro.getSituacao());
				stmt.setString(5, registro.getDataEvento().toString());
				stmt.setString(6, registro.getCompetencia().toString());
				if (registro.getHorario() != null) {
					stmt.setString(7, registro.getHorario().toString());
				} else {
					stmt.setNull(7, Types.VARCHAR);
				}
				if (registro.getDescricao() != null) {
					stmt.setString(8, registro.getDescricao());
				} else {
					stmt.setNull(8, Types.VARCHAR);
				}
				setContaId(stmt, 9, registro.getConta());
				setIntOrNull(stmt, 10, registro.getIdPrevisaoOrigem());
				setIntOrNull(stmt, 11, registro.getIdRecorrencia());

				stmt.executeUpdate();
				try (ResultSet keys = stmt.getGeneratedKeys()) {
					if (keys.next()) {
						registro.setIdentificador(keys.getInt(1));
					}
				}

				if (contaAtualizada != null) {
					atualizarSaldoConta(conn, contaAtualizada);
				}

				conn.commit();
				return registro;
			} catch (Exception e) {
				conn.rollback();
				throw e;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao salvar lançamento financeiro no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Salva transferência interna e atualiza saldos de origem e destino atomicamente em única transação (RF4.7, RF4.36).
	 */
	public TransferenciaInterna salvarTransferenciaAtomica(TransferenciaInterna transferencia) {
		if (transferencia == null) {
			return null;
		}
		String sql = "INSERT INTO lancamento (tipo_lancamento, valor, natureza, situacao, data_evento, competencia, descricao, conta_origem_id, conta_destino_id) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
				stmt.setString(1, "TRANSFERENCIA");
				stmt.setString(2, transferencia.getValor().toPlainString());
				stmt.setString(3, transferencia.getNatureza());
				stmt.setString(4, transferencia.getSituacao());
				stmt.setString(5, transferencia.getDataEvento().toString());
				stmt.setString(6, transferencia.getCompetencia().toString());
				if (transferencia.getDescricao() != null) {
					stmt.setString(7, transferencia.getDescricao());
				} else {
					stmt.setNull(7, Types.VARCHAR);
				}
				setContaId(stmt, 8, transferencia.getContaOrigem());
				setContaId(stmt, 9, transferencia.getContaDestino());

				stmt.executeUpdate();
				try (ResultSet keys = stmt.getGeneratedKeys()) {
					if (keys.next()) {
						transferencia.setIdentificador(keys.getInt(1));
					}
				}

				atualizarSaldosContasDistintas(conn, transferencia.getContaOrigem(), transferencia.getContaDestino());
				conn.commit();
				return transferencia;
			} catch (Exception e) {
				conn.rollback();
				throw e;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao salvar transferência interna no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Salva compra realizada em cartão de crédito no SQLite (RF4.1.2, RN13).
	 */
	public CompraEmCartao salvarCompraEmCartao(CompraEmCartao compra) {
		if (compra == null) {
			return null;
		}
		String sql = "INSERT INTO lancamento (tipo_lancamento, valor, natureza, situacao, data_evento, competencia, descricao, cartao_id, quantidade_parcelas) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
			stmt.setString(1, "COMPRA_CARTAO");
			stmt.setString(2, compra.getValor().toPlainString());
			stmt.setString(3, compra.getNatureza());
			stmt.setString(4, compra.getSituacao());
			stmt.setString(5, compra.getDataEvento().toString());
			stmt.setString(6, compra.getCompetencia().toString());
			if (compra.getDescricao() != null) {
				stmt.setString(7, compra.getDescricao());
			} else {
				stmt.setNull(7, Types.VARCHAR);
			}
			if (compra.getCartao() != null && compra.getCartao().getIdentificador() > 0) {
				stmt.setInt(8, compra.getCartao().getIdentificador());
			} else {
				stmt.setNull(8, Types.INTEGER);
			}
			stmt.setInt(9, compra.getQuantidadeDeParcelas());

			stmt.executeUpdate();
			try (ResultSet keys = stmt.getGeneratedKeys()) {
				if (keys.next()) {
					compra.setIdentificador(keys.getInt(1));
				}
			}
			return compra;
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao salvar compra em cartão no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Atualiza um Registro editado e os saldos das contas envolvidas em única transação (RF4.6, RF4.31).
	 */
	public void atualizarRegistroComSaldo(Registro registro, ContaBancaria contaAnterior, ContaBancaria contaNova) {
		if (registro == null || registro.getIdentificador() <= 0) {
			return;
		}
		String sql = "UPDATE lancamento SET valor = ?, natureza = ?, situacao = ?, data_evento = ?, competencia = ?, horario = ?, descricao = ?, conta_id = ? WHERE id = ?";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setString(1, registro.getValor().toPlainString());
				stmt.setString(2, registro.getNatureza());
				stmt.setString(3, registro.getSituacao());
				stmt.setString(4, registro.getDataEvento().toString());
				stmt.setString(5, registro.getCompetencia().toString());
				if (registro.getHorario() != null) {
					stmt.setString(6, registro.getHorario().toString());
				} else {
					stmt.setNull(6, Types.VARCHAR);
				}
				if (registro.getDescricao() != null) {
					stmt.setString(7, registro.getDescricao());
				} else {
					stmt.setNull(7, Types.VARCHAR);
				}
				setContaId(stmt, 8, registro.getConta());
				stmt.setInt(9, registro.getIdentificador());
				stmt.executeUpdate();

				atualizarSaldosContasDistintas(conn, contaAnterior, contaNova);
				conn.commit();
			} catch (Exception e) {
				conn.rollback();
				throw e;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao atualizar lançamento financeiro no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Atualiza uma TransferenciaInterna editada e todas as contas envolvidas em única transação (RF4.11, RF4.36).
	 */
	public void atualizarTransferenciaAtomica(TransferenciaInterna transferencia,
			ContaBancaria origemAntiga, ContaBancaria destinoAntigo) {
		if (transferencia == null || transferencia.getIdentificador() <= 0) {
			return;
		}
		String sql = "UPDATE lancamento SET valor = ?, data_evento = ?, competencia = ?, conta_origem_id = ?, conta_destino_id = ? WHERE id = ?";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setString(1, transferencia.getValor().toPlainString());
				stmt.setString(2, transferencia.getDataEvento().toString());
				stmt.setString(3, transferencia.getCompetencia().toString());
				setContaId(stmt, 4, transferencia.getContaOrigem());
				setContaId(stmt, 5, transferencia.getContaDestino());
				stmt.setInt(6, transferencia.getIdentificador());
				stmt.executeUpdate();

				atualizarSaldosContasDistintas(conn, origemAntiga, destinoAntigo,
						transferencia.getContaOrigem(), transferencia.getContaDestino());
				conn.commit();
			} catch (Exception e) {
				conn.rollback();
				throw e;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao atualizar transferência interna no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Exclui lançamento e persiste os saldos revertidos das contas afetadas em única transação (RF4.15, RF4.36).
	 */
	public void excluirLancamentoComSaldo(int idLancamento, ContaBancaria... contasAfetadas) {
		String sql = "DELETE FROM lancamento WHERE id = ?";

		try (Connection conn = FabricaConexao.getConexao()) {
			conn.setAutoCommit(false);
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setInt(1, idLancamento);
				stmt.executeUpdate();

				atualizarSaldosContasDistintas(conn, contasAfetadas);
				conn.commit();
			} catch (Exception e) {
				conn.rollback();
				throw e;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao excluir lançamento no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Confirma previsão do mês corrente in-place e atualiza saldo da conta atomicamente (RF4.20).
	 */
	public void confirmarPrevisaoNoMesCorrenteAtomica(Registro previsaoAtualizada, ContaBancaria conta) {
		atualizarRegistroComSaldo(previsaoAtualizada, conta, null);
	}

	/**
	 * Confirma previsão histórica criando novo Registro realizado vinculado e atualizando saldo atomicamente (RF4.20, RN27).
	 */
	public Registro confirmarPrevisaoHistoricaAtomica(Registro novoRealizado, ContaBancaria conta) {
		return salvarRegistroComSaldo(novoRealizado, conta);
	}

	/**
	 * Verifica se já existe lançamento realizado vinculado a uma previsão histórica (RN27 - impede confirmação duplicada).
	 */
	public boolean existeRealizadoVinculado(int idPrevisaoOrigem) {
		String sql = "SELECT COUNT(*) FROM lancamento WHERE previsao_origem_id = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, idPrevisaoOrigem);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() && rs.getInt(1) > 0;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao verificar vínculo de previsão: " + e.getMessage(), e);
		}
	}

	/**
	 * Verifica se uma conta possui movimentações vinculadas no SQLite (integração RF3.3.1 / RF3.4).
	 */
	public boolean contaPossuiMovimentacoes(int contaId) {
		if (contaId <= 0) {
			return false;
		}
		String sql = "SELECT COUNT(*) FROM lancamento WHERE conta_id = ? OR conta_origem_id = ? OR conta_destino_id = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, contaId);
			stmt.setInt(2, contaId);
			stmt.setInt(3, contaId);
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() && rs.getInt(1) > 0;
			}
		} catch (SQLException e) {
			throw new IllegalStateException("Erro ao verificar movimentações da conta: " + e.getMessage(), e);
		}
	}

	public LancamentoFinanceiro buscarPorId(int id, List<ContaBancaria> contasConhecidas) {
		return buscarPorId(id, contasConhecidas, null);
	}

	public LancamentoFinanceiro buscarPorId(int id, List<ContaBancaria> contasConhecidas, List<Cartao> cartoesConhecidos) {
		String sql = "SELECT * FROM lancamento WHERE id = ?";
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, id);
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					return mapearLancamento(rs, contas, cartoesConhecidos);
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao buscar lançamento por id: " + e.getMessage(), e);
		}
		return null;
	}

	public ArrayList<LancamentoFinanceiro> listarTodos(List<ContaBancaria> contasConhecidas) {
		return listarTodos(contasConhecidas, null);
	}

	public ArrayList<LancamentoFinanceiro> listarTodos(List<ContaBancaria> contasConhecidas, List<Cartao> cartoesConhecidos) {
		ArrayList<LancamentoFinanceiro> lista = new ArrayList<>();
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();
		String sql = "SELECT * FROM lancamento ORDER BY data_evento DESC, id DESC";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql);
			 ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				LancamentoFinanceiro item = mapearLancamento(rs, contas, cartoesConhecidos);
				if (item != null) {
					lista.add(item);
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao listar lançamentos: " + e.getMessage(), e);
		}
		return lista;
	}

	/**
	 * Consulta lançamentos filtrados por natureza e competência opcional, ordenados por data decrescente e id decrescente (RF4.32, RN29).
	 */
	public ArrayList<LancamentoFinanceiro> buscarPorFiltroECompetencia(String filtro, YearMonth competencia,
			List<ContaBancaria> contasConhecidas, List<Cartao> cartoesConhecidos) {
		String filtroNorm = filtro == null ? "" : filtro.trim().toLowerCase();
		String condicaoFiltro;
		if (filtroNorm.isEmpty() || "todos".equals(filtroNorm) || "todas".equals(filtroNorm)) {
			condicaoFiltro = "tipo_lancamento IN ('REGISTRO', 'TRANSFERENCIA')";
		} else if ("receita".equals(filtroNorm)) {
			condicaoFiltro = "tipo_lancamento = 'REGISTRO' AND LOWER(natureza) = 'receita'";
		} else if ("despesa".equals(filtroNorm)) {
			condicaoFiltro = "tipo_lancamento = 'REGISTRO' AND LOWER(natureza) = 'despesa'";
		} else if ("transferência interna".equals(filtroNorm) || "transferencia interna".equals(filtroNorm)
				|| "transferencia".equals(filtroNorm)) {
			condicaoFiltro = "tipo_lancamento = 'TRANSFERENCIA'";
		} else if ("compra em cartão".equals(filtroNorm) || "compra em cartao".equals(filtroNorm)
				|| "compra".equals(filtroNorm)) {
			condicaoFiltro = "tipo_lancamento = 'COMPRA_CARTAO'";
		} else {
			return new ArrayList<>();
		}

		StringBuilder sql = new StringBuilder("SELECT * FROM lancamento WHERE ").append(condicaoFiltro);
		if (competencia != null) {
			sql.append(" AND competencia = ?");
		}
		sql.append(" ORDER BY data_evento DESC, id DESC");

		ArrayList<LancamentoFinanceiro> lista = new ArrayList<>();
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
			if (competencia != null) {
				stmt.setString(1, competencia.toString());
			}
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					LancamentoFinanceiro item = mapearLancamento(rs, contas, cartoesConhecidos);
					if (item != null) {
						lista.add(item);
					}
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao consultar lançamentos financeiros filtrados: " + e.getMessage(), e);
		}
		return lista;
	}

	/**
	 * Consulta receitas, despesas e transferências em que a conta participa como origem ou destino (RF4.33).
	 */
	public ArrayList<LancamentoFinanceiro> buscarPorConta(int contaId,
			List<ContaBancaria> contasConhecidas, List<Cartao> cartoesConhecidos) {
		ArrayList<LancamentoFinanceiro> lista = new ArrayList<>();
		if (contaId <= 0) {
			return lista;
		}
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();
		String sql = "SELECT * FROM lancamento WHERE conta_id = ? OR conta_origem_id = ? OR conta_destino_id = ? "
				+ "ORDER BY data_evento DESC, id DESC";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, contaId);
			stmt.setInt(2, contaId);
			stmt.setInt(3, contaId);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					LancamentoFinanceiro item = mapearLancamento(rs, contas, cartoesConhecidos);
					if (item != null) {
						lista.add(item);
					}
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao consultar lançamentos da conta: " + e.getMessage(), e);
		}
		return lista;
	}

	/**
	 * Consulta compras vinculadas a um cartão de crédito específico, ordenadas por data e id decrescentes (RF4.34, RN29).
	 */
	public ArrayList<CompraEmCartao> buscarComprasPorCartao(int cartaoId,
			List<ContaBancaria> contasConhecidas, List<Cartao> cartoesConhecidos) {
		ArrayList<CompraEmCartao> lista = new ArrayList<>();
		if (cartaoId <= 0) {
			return lista;
		}
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();
		String sql = "SELECT * FROM lancamento WHERE tipo_lancamento = 'COMPRA_CARTAO' AND cartao_id = ? "
				+ "ORDER BY data_evento DESC, id DESC";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, cartaoId);
			try (ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					LancamentoFinanceiro item = mapearLancamento(rs, contas, cartoesConhecidos);
					if (item instanceof CompraEmCartao compra) {
						lista.add(compra);
					}
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao consultar compras do cartão: " + e.getMessage(), e);
		}
		return lista;
	}

	/**
	 * Verifica se já existe ocorrência própria gerada para o par recorrência/mês (exclui confirmações tardias com previsao_origem_id) (RF4.9, RN12).
	 */
	public boolean existeOcorrenciaRecorrenciaNoMes(int recorrenciaId, YearMonth competencia) {
		if (recorrenciaId <= 0 || competencia == null) {
			return false;
		}
		String sql = "SELECT COUNT(*) FROM lancamento WHERE recorrencia_id = ? AND competencia = ? AND previsao_origem_id IS NULL";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, recorrenciaId);
			stmt.setString(2, competencia.toString());
			try (ResultSet rs = stmt.executeQuery()) {
				return rs.next() && rs.getInt(1) > 0;
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao verificar ocorrência de recorrência no mês: " + e.getMessage(), e);
		}
	}

	/**
	 * Busca a ocorrência mensal própria de uma recorrência na competência informada (RF4.13, RF4.14).
	 */
	public Registro buscarOcorrenciaRecorrenciaNoMes(int recorrenciaId, YearMonth competencia,
			List<ContaBancaria> contasConhecidas) {
		if (recorrenciaId <= 0 || competencia == null) {
			return null;
		}
		List<ContaBancaria> contas = contasConhecidas != null ? contasConhecidas : new RepositorioDeContas().obterContas();
		String sql = "SELECT * FROM lancamento WHERE recorrencia_id = ? AND competencia = ? AND previsao_origem_id IS NULL LIMIT 1";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setInt(1, recorrenciaId);
			stmt.setString(2, competencia.toString());
			try (ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					LancamentoFinanceiro item = mapearLancamento(rs, contas, null);
					if (item instanceof Registro reg) {
						return reg;
					}
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao buscar ocorrência de recorrência no mês: " + e.getMessage(), e);
		}
		return null;
	}

	/**
	 * Atualiza somente a situação de um registro preservando os demais dados para auditoria (RF4.14, RF4.5.1).
	 */
	public void atualizarSituacaoRegistro(int idLancamento, String novaSituacao) {
		if (idLancamento <= 0 || novaSituacao == null) {
			return;
		}
		String sql = "UPDATE lancamento SET situacao = ? WHERE id = ?";
		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, Registro.normalizarSituacao(novaSituacao));
			stmt.setInt(2, idLancamento);
			stmt.executeUpdate();
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao atualizar situação do lançamento no SQLite: " + e.getMessage(), e);
		}
	}

	private LancamentoFinanceiro mapearLancamento(ResultSet rs, List<ContaBancaria> contas, List<Cartao> cartoes) throws SQLException {
		int id = rs.getInt("id");
		String tipo = rs.getString("tipo_lancamento");
		BigDecimal valor = new BigDecimal(rs.getString("valor"));
		String natureza = rs.getString("natureza");
		String situacao = rs.getString("situacao");
		LocalDate dataEvento = LocalDate.parse(rs.getString("data_evento"));
		YearMonth competencia = YearMonth.parse(rs.getString("competencia"));
		String horarioStr = rs.getString("horario");
		LocalTime horario = horarioStr != null ? LocalTime.parse(horarioStr) : null;
		String descricao = rs.getString("descricao");
		Integer idPrevOrig = rs.getObject("previsao_origem_id") != null ? rs.getInt("previsao_origem_id") : null;
		Integer idRec = rs.getObject("recorrencia_id") != null ? rs.getInt("recorrencia_id") : null;

		if ("TRANSFERENCIA".equalsIgnoreCase(tipo)) {
			ContaBancaria origem = localizarConta(contas, rs.getObject("conta_origem_id") != null ? rs.getInt("conta_origem_id") : -1);
			ContaBancaria destino = localizarConta(contas, rs.getObject("conta_destino_id") != null ? rs.getInt("conta_destino_id") : -1);
			TransferenciaInterna t = new TransferenciaInterna(valor, dataEvento, origem, destino);
			t.setIdentificador(id);
			t.setCompetencia(competencia);
			t.setSituacao(situacao);
			t.setDescricao(descricao);
			t.setIdPrevisaoOrigem(idPrevOrig);
			t.setIdRecorrencia(idRec);
			return t;
		} else if ("COMPRA_CARTAO".equalsIgnoreCase(tipo)) {
			int cartaoId = rs.getObject("cartao_id") != null ? rs.getInt("cartao_id") : -1;
			int qtdParcelas = rs.getObject("quantidade_parcelas") != null ? rs.getInt("quantidade_parcelas") : 1;
			Cartao cartao = localizarCartao(cartoes, cartaoId);
			CompraEmCartao c = new CompraEmCartao(cartao, valor, dataEvento, qtdParcelas, descricao);
			c.setIdentificador(id);
			c.setCompetencia(competencia);
			c.setSituacao(situacao);
			c.setIdPrevisaoOrigem(idPrevOrig);
			c.setIdRecorrencia(idRec);
			return c;
		} else {
			ContaBancaria conta = localizarConta(contas, rs.getObject("conta_id") != null ? rs.getInt("conta_id") : -1);
			Registro r = new Registro(valor, natureza, situacao, dataEvento, competencia, horario, descricao, conta);
			r.setIdentificador(id);
			r.setIdPrevisaoOrigem(idPrevOrig);
			r.setIdRecorrencia(idRec);
			return r;
		}
	}

	private ContaBancaria localizarConta(List<ContaBancaria> contas, int id) {
		if (contas == null || id <= 0) {
			return null;
		}
		for (ContaBancaria c : contas) {
			if (c.getIdentificador() == id) {
				return c;
			}
		}
		return null;
	}

	private Cartao localizarCartao(List<Cartao> cartoes, int id) {
		if (id <= 0) {
			return null;
		}
		if (cartoes != null) {
			for (Cartao c : cartoes) {
				if (c.getIdentificador() == id) {
					return c;
				}
			}
		}
		Cartao stub = new Cartao();
		stub.setIdentificador(id);
		return stub;
	}

	private void atualizarSaldosContasDistintas(Connection conn, ContaBancaria... contas) throws SQLException {
		if (contas == null) {
			return;
		}
		Map<Integer, ContaBancaria> distintas = new LinkedHashMap<>();
		for (ContaBancaria c : contas) {
			if (c != null && c.getIdentificador() > 0) {
				distintas.put(c.getIdentificador(), c);
			}
		}
		for (ContaBancaria c : distintas.values()) {
			atualizarSaldoConta(conn, c);
		}
	}

	private void atualizarSaldoConta(Connection conn, ContaBancaria conta) throws SQLException {
		if (conta == null || conta.getIdentificador() <= 0 || conta.getSaldo() == null) {
			return;
		}
		String sql = "UPDATE conta SET saldo = ? WHERE id = ?";
		try (PreparedStatement stmt = conn.prepareStatement(sql)) {
			stmt.setString(1, ContaBancaria.normalizarValorMonetario(conta.getSaldo()).toPlainString());
			stmt.setInt(2, conta.getIdentificador());
			stmt.executeUpdate();
		}
	}

	private void setContaId(PreparedStatement stmt, int idx, ContaBancaria conta) throws SQLException {
		if (conta != null && conta.getIdentificador() > 0) {
			stmt.setInt(idx, conta.getIdentificador());
		} else {
			stmt.setNull(idx, Types.INTEGER);
		}
	}

	private void setIntOrNull(PreparedStatement stmt, int idx, Integer valor) throws SQLException {
		if (valor != null && valor > 0) {
			stmt.setInt(idx, valor);
		} else {
			stmt.setNull(idx, Types.INTEGER);
		}
	}

}
