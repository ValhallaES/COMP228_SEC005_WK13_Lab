package application;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Hashtable;

public class LottoDatabase {

	static final String DB_URL = "jdbc:mysql://localhost:3306/lottodb";
	static final String USER = "root";
	static final String PASS = "123456";

	static {
		try {
			Class.forName("com.mysql.cj.jdbc.Driver");
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException("MySQL JDBC driver not found.", e);
		}
	}

	public static void saveResult(int runNumber, String threadName, String numbers) throws SQLException {
		String sql = "INSERT INTO lotto_results (run_number, thread_name, numbers) VALUES (?, ?, ?)";
		try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
				PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setInt(1, runNumber);
			ps.setString(2, threadName);
			ps.setString(3, numbers);
			ps.executeUpdate();
		}
	}

	public static Hashtable<Integer, String> loadResults() throws SQLException {
		Hashtable<Integer, String> results = new Hashtable<>();
		try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
				Statement stmt = conn.createStatement();
				ResultSet rs = stmt.executeQuery("SELECT id, numbers FROM lotto_results")) {
			while (rs.next()) {
				int id = rs.getInt("id");
				String numbers = rs.getString("numbers");
				results.put(id, numbers);
			}
		}
		return results;
	}
}