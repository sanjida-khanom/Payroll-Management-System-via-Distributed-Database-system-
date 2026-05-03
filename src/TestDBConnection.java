import java.sql.Connection;
import java.sql.SQLException;

public class TestDBConnection {
    public static void main(String[] args) {
        try {
            Connection conn = DBUtil.getConnection("hrpayrolldb");
            if (conn != null) {
                System.out.println("Connection successful!");
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
}
