package br.unesp.fct.sgfp.model;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Fábrica de conexões para o banco de dados SQLite local.
 * Gerencia a conexão com o banco e inicializa as tabelas caso não existam.
 */
public class FabricaConexao {

    private static String urlBanco = "jdbc:sqlite:sgfp.db";

    /**
     * Define uma URL customizada de conexão (útil para testes unitários com banco em memória).
     * @param url URL JDBC (ex: "jdbc:sqlite::memory:")
     */
    public static void setUrlBanco(String url) {
        urlBanco = url;
    }

    /**
     * Retorna a URL atual de conexão.
     */
    public static String getUrlBanco() {
        return urlBanco;
    }

    /**
     * Obtém uma nova conexão com o banco de dados SQLite.
     * @return Conexão ativa
     * @throws SQLException Se ocorrer falha na conexão
     */
    public static Connection getConexao() throws SQLException {
        return DriverManager.getConnection(urlBanco);
    }

    /**
     * Inicializa a estrutura das tabelas (Perfil e Contas) caso ainda não existam.
     */
    public static void inicializarBanco() {
        String ddlPerfil = """
            CREATE TABLE IF NOT EXISTS perfil (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nome TEXT NOT NULL UNIQUE,
                senha TEXT NOT NULL,
                pergunta_seguranca TEXT,
                resposta_seguranca TEXT
            );
        """;

        // DESVIO DCD (Astah Sprint 2): saldo e saldo_inicial armazenados como TEXT para preservar precisão exata de BigDecimal (RNF4.1);
        // nome sem UNIQUE para suportar múltiplas contas com mesmo nome distinguidas por id/identificador (RF4.7.1);
        // agencia e numero_conta em TEXT para preservar zeros à esquerda e até 12 dígitos (RF3.1.2, RN03).
        String ddlConta = """
            CREATE TABLE IF NOT EXISTS conta (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                perfil_id INTEGER,
                nome TEXT NOT NULL,
                tipo TEXT NOT NULL,
                saldo TEXT NOT NULL,
                saldo_inicial TEXT NOT NULL DEFAULT '0.00',
                data_referencia TEXT NOT NULL,
                status TEXT NOT NULL,
                banco TEXT,
                agencia TEXT,
                numero_conta TEXT,
                FOREIGN KEY(perfil_id) REFERENCES perfil(id)
            );
        """;

        try (Connection conn = getConexao();
             Statement stmt = conn.createStatement()) {
            stmt.execute(ddlPerfil);
            migrarTabelaPerfilSeNecessario(conn);
            stmt.execute(ddlConta);
            migrarTabelaContaSeNecessario(conn, ddlConta);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS lancamento (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    tipo_lancamento TEXT NOT NULL,
                    valor TEXT NOT NULL,
                    natureza TEXT NOT NULL,
                    situacao TEXT NOT NULL,
                    data_evento TEXT NOT NULL,
                    competencia TEXT NOT NULL,
                    horario TEXT,
                    descricao TEXT,
                    conta_id INTEGER,
                    conta_origem_id INTEGER,
                    conta_destino_id INTEGER,
                    cartao_id INTEGER,
                    quantidade_parcelas INTEGER,
                    previsao_origem_id INTEGER,
                    recorrencia_id INTEGER,
                    FOREIGN KEY(conta_id) REFERENCES conta(id),
                    FOREIGN KEY(conta_origem_id) REFERENCES conta(id),
                    FOREIGN KEY(conta_destino_id) REFERENCES conta(id)
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS recorrencia (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    natureza TEXT NOT NULL,
                    valor TEXT NOT NULL,
                    descricao TEXT,
                    conta_id INTEGER NOT NULL,
                    data_inicio TEXT NOT NULL,
                    dia_repeticao INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    FOREIGN KEY(conta_id) REFERENCES conta(id)
                );
            """);
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao inicializar o banco de dados SQLite: " + e.getMessage(), e);
        }
    }

    private static void migrarTabelaPerfilSeNecessario(Connection conn) throws SQLException {
        boolean temPergunta = false;
        boolean temResposta = false;
        try (Statement infoStmt = conn.createStatement();
             ResultSet rs = infoStmt.executeQuery("PRAGMA table_info(perfil)")) {
            while (rs.next()) {
                String col = rs.getString("name");
                if ("pergunta_seguranca".equalsIgnoreCase(col)) {
                    temPergunta = true;
                } else if ("resposta_seguranca".equalsIgnoreCase(col)) {
                    temResposta = true;
                }
            }
        }
        try (Statement alterStmt = conn.createStatement()) {
            if (!temPergunta) {
                alterStmt.execute("ALTER TABLE perfil ADD COLUMN pergunta_seguranca TEXT");
            }
            if (!temResposta) {
                alterStmt.execute("ALTER TABLE perfil ADD COLUMN resposta_seguranca TEXT");
            }
        }
    }

    private static void migrarTabelaContaSeNecessario(Connection conn, String ddlConta) throws SQLException {
        boolean temSaldoInicial = false;
        boolean possuiUniqueLegado = false;

        try (Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("PRAGMA table_info(conta)")) {
                while (rs.next()) {
                    if ("saldo_inicial".equalsIgnoreCase(rs.getString("name"))) {
                        temSaldoInicial = true;
                        break;
                    }
                }
            }
            try (ResultSet rsDdl = stmt.executeQuery("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'conta'")) {
                if (rsDdl.next()) {
                    String sqlAtual = rsDdl.getString("sql");
                    if (sqlAtual != null && sqlAtual.toUpperCase().contains("UNIQUE")) {
                        possuiUniqueLegado = true;
                    }
                }
            }
        }

        if (temSaldoInicial && !possuiUniqueLegado) {
            return;
        }

        try (Statement fkOff = conn.createStatement()) {
            fkOff.execute("PRAGMA foreign_keys = OFF");
        }

        boolean autoCommitOriginal = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("DROP TABLE IF EXISTS conta_legacy");
            stmt.execute("ALTER TABLE conta RENAME TO conta_legacy");
            stmt.execute(ddlConta);

            if (temSaldoInicial) {
                stmt.execute("INSERT INTO conta (id, perfil_id, nome, tipo, saldo, saldo_inicial, data_referencia, status, banco, agencia, numero_conta) "
                        + "SELECT id, perfil_id, nome, tipo, CAST(saldo AS TEXT), CAST(saldo_inicial AS TEXT), data_referencia, status, banco, agencia, numero_conta FROM conta_legacy");
            } else {
                stmt.execute("INSERT INTO conta (id, perfil_id, nome, tipo, saldo, saldo_inicial, data_referencia, status, banco, agencia, numero_conta) "
                        + "SELECT id, perfil_id, nome, tipo, CAST(saldo AS TEXT), CAST(saldo AS TEXT), data_referencia, status, banco, agencia, numero_conta FROM conta_legacy");
            }
            stmt.execute("DROP TABLE conta_legacy");
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(autoCommitOriginal);
            try (Statement fkOn = conn.createStatement()) {
                fkOn.execute("PRAGMA foreign_keys = ON");
            }
        }
    }
}
