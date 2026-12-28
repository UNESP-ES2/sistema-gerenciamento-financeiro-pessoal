package br.unesp.fct.sgfp.model;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;

/**
 * Repositório SQLite para persistência de contas bancárias e carteiras (Seção 3.1.3).
 * Implementado conforme atualização do Diagramas.asta na Sprint 2.
 */
public class RepositorioDeContas {

	public RepositorioDeContas() {
		FabricaConexao.inicializarBanco();
	}

	/**
	 * Persiste uma nova conta bancária no banco SQLite e preenche seu identificador gerado (RF3.1).
	 */
	public ContaBancaria salvarConta(ContaBancaria conta) {
		if (conta == null) {
			return null;
		}

		String sql = "INSERT INTO conta (perfil_id, nome, tipo, saldo, saldo_inicial, data_referencia, status, banco, agencia, numero_conta) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
			Integer perfilId = obterPerfilIdAtivo(conn);
			if (perfilId != null) {
				stmt.setInt(1, perfilId);
			} else {
				stmt.setNull(1, Types.INTEGER);
			}

			preencherParametrosConta(stmt, conta, 2);
			stmt.executeUpdate();

			try (ResultSet keys = stmt.getGeneratedKeys()) {
				if (keys.next()) {
					conta.setIdentificador(keys.getInt(1));
				}
			}
			return conta;
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao salvar conta no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Atualiza os dados de uma conta bancária existente no SQLite (RF3.3, RF3.6, RF3.7).
	 */
	public ContaBancaria atualizarConta(ContaBancaria conta) {
		if (conta == null) {
			return null;
		}

		boolean usarId = conta.getIdentificador() > 0;
		String sql = usarId
				? "UPDATE conta SET nome = ?, tipo = ?, saldo = ?, saldo_inicial = ?, data_referencia = ?, status = ?, banco = ?, agencia = ?, numero_conta = ? WHERE id = ?"
				: "UPDATE conta SET nome = ?, tipo = ?, saldo = ?, saldo_inicial = ?, data_referencia = ?, status = ?, banco = ?, agencia = ?, numero_conta = ? WHERE LOWER(nome) = LOWER(?)";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql)) {
			preencherParametrosConta(stmt, conta, 1);
			if (usarId) {
				stmt.setInt(10, conta.getIdentificador());
			} else {
				stmt.setString(10, conta.getNomeDaContaBancaria());
			}
			stmt.executeUpdate();
			return conta;
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao atualizar conta no SQLite: " + e.getMessage(), e);
		}
	}

	/**
	 * Recupera todas as contas bancárias e carteiras persistidas no SQLite (RF3.2, RF3.5).
	 */
	public ArrayList<ContaBancaria> obterContas() {
		ArrayList<ContaBancaria> contas = new ArrayList<>();
		String sql = "SELECT id, nome, tipo, saldo, saldo_inicial, data_referencia, status, banco, agencia, numero_conta FROM conta ORDER BY id ASC";

		try (Connection conn = FabricaConexao.getConexao();
			 PreparedStatement stmt = conn.prepareStatement(sql);
			 ResultSet rs = stmt.executeQuery()) {
			while (rs.next()) {
				ContaBancaria conta = mapearConta(rs);
				if (conta != null) {
					contas.add(conta);
				}
			}
		} catch (SQLException e) {
			throw new RuntimeException("Erro ao consultar contas no SQLite: " + e.getMessage(), e);
		}
		return contas;
	}

	private void preencherParametrosConta(PreparedStatement stmt, ContaBancaria conta, int offset) throws SQLException {
		BigDecimal saldo = ContaBancaria.normalizarValorMonetario(conta.getSaldo());
		BigDecimal saldoInicial = conta.getSaldoInicial() != null
				? ContaBancaria.normalizarValorMonetario(conta.getSaldoInicial())
				: saldo;

		stmt.setString(offset, conta.getNomeDaContaBancaria());
		stmt.setString(offset + 1, conta.getTipo());
		stmt.setString(offset + 2, saldo != null ? saldo.toPlainString() : "0.00");
		stmt.setString(offset + 3, saldoInicial != null ? saldoInicial.toPlainString() : "0.00");
		stmt.setString(offset + 4, formatarDataIso(conta.getDataDeReferencia()));
		stmt.setString(offset + 5, conta.getStatus() != null ? conta.getStatus() : "ativo");

		if (conta instanceof ContaCorrente cc) {
			stmt.setString(offset + 6, cc.getNomeDoBanco());
			stmt.setString(offset + 7, cc.getNumeroDaAgencia());
			stmt.setString(offset + 8, cc.getNumeroDaConta());
		} else if (conta instanceof Poupanca cp) {
			stmt.setString(offset + 6, cp.getNomeDoBanco());
			stmt.setString(offset + 7, cp.getNumeroDaAgencia());
			stmt.setString(offset + 8, cp.getNumeroDaConta());
		} else {
			stmt.setNull(offset + 6, Types.VARCHAR);
			stmt.setNull(offset + 7, Types.VARCHAR);
			stmt.setNull(offset + 8, Types.VARCHAR);
		}
	}

	private ContaBancaria mapearConta(ResultSet rs) throws SQLException {
		int id = rs.getInt("id");
		String nome = rs.getString("nome");
		String tipo = rs.getString("tipo");
		BigDecimal saldo = parseBigDecimal(rs.getString("saldo"));
		BigDecimal saldoInicial = parseBigDecimal(rs.getString("saldo_inicial"));
		Date dataRef = parseDataIso(rs.getString("data_referencia"));
		String status = rs.getString("status");
		String banco = rs.getString("banco");
		String agencia = rs.getString("agencia");
		String numeroConta = rs.getString("numero_conta");

		ContaBancaria conta;
		if (tipo != null && tipo.equalsIgnoreCase("conta corrente")) {
			conta = ContaCorrente.criar(nome, tipo, saldo, dataRef, banco, agencia, numeroConta);
		} else if (tipo != null && (tipo.equalsIgnoreCase("poupanca") || tipo.equalsIgnoreCase("poupança"))) {
			conta = Poupanca.criar(nome, tipo, saldo, dataRef, banco, agencia, numeroConta);
		} else {
			conta = CarteiraDeDinheiro.criar(nome, tipo, saldo, dataRef);
		}

		conta.setIdentificador(id);
		conta.setSaldoInicial(saldoInicial);
		if (status != null) {
			conta.setStatus(status);
		}
		return conta;
	}

	private Integer obterPerfilIdAtivo(Connection conn) {
		try (PreparedStatement stmt = conn.prepareStatement("SELECT id FROM perfil LIMIT 1");
			 ResultSet rs = stmt.executeQuery()) {
			if (rs.next()) {
				return rs.getInt("id");
			}
		} catch (SQLException ignored) {
		}
		return null;
	}

	private String formatarDataIso(Date data) {
		if (data == null) {
			return LocalDate.now().toString();
		}
		return data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString();
	}

	private Date parseDataIso(String iso) {
		if (iso == null || iso.isBlank()) {
			return new Date();
		}
		LocalDate ld = LocalDate.parse(iso);
		return Date.from(ld.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}

	private BigDecimal parseBigDecimal(String valor) {
		if (valor == null || valor.isBlank()) {
			return BigDecimal.ZERO.setScale(2);
		}
		return ContaBancaria.normalizarValorMonetario(new BigDecimal(valor));
	}

}
