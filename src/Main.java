import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.util.HashSet;
import java.util.Set;

class DBUtil {
    public static Connection getConnection(String dbName) throws SQLException {
        String url = "jdbc:mysql://localhost:3306/" + dbName;
        String user = "root";
        String pass = "";
        return DriverManager.getConnection(url, user, pass);
    }

    public static int getDepartmentId(String departmentName, String dbName) throws SQLException {
        try (Connection conn = getConnection(dbName)) {
            String sql = "SELECT department_id FROM departments WHERE department_name = ?";
            PreparedStatement stmt = conn.prepareStatement(sql);
            stmt.setString(1, departmentName);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("department_id");
            } else {
                throw new SQLException("Department not found: " + departmentName);
            }
        }
    }

    public static void replicateEmployee(int id, String name, int deptId) throws SQLException {
        String[] dbs = {"hrpayrolldb", "itpayrolldb", "financepayrolldb"};
        for (String db : dbs) {
            try (Connection conn = getConnection(db)) {
                String sql = "REPLACE INTO employees (employee_id, employee_name, department_id) VALUES (?, ?, ?)";
                PreparedStatement stmt = conn.prepareStatement(sql);
                stmt.setInt(1, id);
                stmt.setString(2, name);
                stmt.setInt(3, deptId);
                stmt.executeUpdate();
            }
        }
    }

    public static void deleteEmployee(int id) throws SQLException {
        String[] dbs = {"hrpayrolldb", "itpayrolldb", "financepayrolldb"};
        for (String db : dbs) {
            try (Connection conn = getConnection(db)) {
                String sql = "DELETE FROM employees WHERE employee_id = ?";
                PreparedStatement stmt = conn.prepareStatement(sql);
                stmt.setInt(1, id);
                stmt.executeUpdate();
            }
        }
    }

    public static boolean employeeExists(int id, String dbName) throws SQLException {
        try (Connection conn = getConnection(dbName)) {
            String sql = "SELECT * FROM employees WHERE employee_id = ?";
            PreparedStatement stmt = conn.prepareStatement(sql);
            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();
            return rs.next();
        }
    }

    public static boolean employeeCredentialsMatch(int id, String name, String dbName) throws SQLException {
        try (Connection conn = getConnection(dbName)) {
            String sql = "SELECT * FROM employees WHERE employee_id = ? AND employee_name = ?";
            PreparedStatement stmt = conn.prepareStatement(sql);
            stmt.setInt(1, id);
            stmt.setString(2, name);
            ResultSet rs = stmt.executeQuery();
            return rs.next();
        }
    }
}

public class Main {
    public static void main(String[] args) {
        JFrame frame = new JFrame("Payroll Management System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(700, 600);

        JTabbedPane tabbedPane = new JTabbedPane();

        // Submit Payroll Panel
        JPanel submitPanel = new JPanel(new GridLayout(8, 2, 5, 5));
        JTextField idField = new JTextField();
        JTextField nameField = new JTextField();
        String[] departments = {"hr", "it", "finance"};
        JComboBox<String> deptComboBox = new JComboBox<>(departments);
        JTextField basicField = new JTextField();
        JTextField bonusField = new JTextField();
        JTextField deductField = new JTextField();
        JButton submitButton = new JButton("Submit Payroll");
        JLabel submitMessage = new JLabel("");

        submitPanel.add(new JLabel("Employee ID:")); submitPanel.add(idField);
        submitPanel.add(new JLabel("Employee Name:")); submitPanel.add(nameField);
        submitPanel.add(new JLabel("Department Name:")); submitPanel.add(deptComboBox);
        submitPanel.add(new JLabel("Basic Salary:")); submitPanel.add(basicField);
        submitPanel.add(new JLabel("Bonus:")); submitPanel.add(bonusField);
        submitPanel.add(new JLabel("Deductions:")); submitPanel.add(deductField);
        submitPanel.add(submitButton); submitPanel.add(submitMessage);

        submitButton.addActionListener(e -> {
            try {
                int id = Integer.parseInt(idField.getText().trim());
                String name = nameField.getText().trim();
                String deptName = (String) deptComboBox.getSelectedItem();
                double basic = Double.parseDouble(basicField.getText().trim());
                double bonus = Double.parseDouble(bonusField.getText().trim());
                double deduct = Double.parseDouble(deductField.getText().trim());
                double total = basic + bonus - deduct;

                String dbName;
                switch (deptName.toLowerCase()) {
                    case "hr" -> dbName = "hrpayrolldb";
                    case "it" -> dbName = "itpayrolldb";
                    case "finance" -> dbName = "financepayrolldb";
                    default -> throw new Exception("Invalid department");
                }

                if (!DBUtil.employeeExists(id, dbName)) {
                    submitMessage.setText("❌ Not in the employee list.");
                    submitMessage.setForeground(Color.RED);
                    return;
                }

                if (!DBUtil.employeeCredentialsMatch(id, name, dbName)) {
                    submitMessage.setText("❌ Wrong credentials.");
                    submitMessage.setForeground(Color.RED);
                    return;
                }

                int deptId = DBUtil.getDepartmentId(deptName, dbName);

                try (Connection conn = DBUtil.getConnection(dbName)) {
                    String sql = "INSERT INTO payroll (employee_id, department_id, basic_salary, bonus, deductions, total_salary) VALUES (?, ?, ?, ?, ?, ?)";
                    PreparedStatement stmt = conn.prepareStatement(sql);
                    stmt.setInt(1, id);
                    stmt.setInt(2, deptId);
                    stmt.setDouble(3, basic);
                    stmt.setDouble(4, bonus);
                    stmt.setDouble(5, deduct);
                    stmt.setDouble(6, total);
                    stmt.executeUpdate();
                }

                submitMessage.setText("✅ Payroll submitted successfully");
                submitMessage.setForeground(Color.GREEN);
            } catch (Exception ex) {
                submitMessage.setText("❌ Error: " + ex.getMessage());
                submitMessage.setForeground(Color.RED);
            }
        });

        // Query Panel
        JPanel queryPanel = new JPanel(new BorderLayout());
        JPanel queryTop = new JPanel(new FlowLayout());
        JTextField searchField = new JTextField(15);
        JButton searchButton = new JButton("Search");
        JLabel resultLabel = new JLabel("Enter Employee ID to search.");

        queryTop.add(new JLabel("Employee ID:"));
        queryTop.add(searchField);
        queryTop.add(searchButton);

        queryPanel.add(queryTop, BorderLayout.NORTH);
        queryPanel.add(resultLabel, BorderLayout.CENTER);

        searchButton.addActionListener(e -> {
            String id = searchField.getText().trim();
            String[] dbs = {"hrpayrolldb", "itpayrolldb", "financepayrolldb"};
            boolean found = false;

            for (String db : dbs) {
                try (Connection conn = DBUtil.getConnection(db)) {
                    String sql = "SELECT e.employee_name, d.department_name, p.* FROM payroll p JOIN employees e ON p.employee_id = e.employee_id JOIN departments d ON p.department_id = d.department_id WHERE p.employee_id = ?";
                    PreparedStatement stmt = conn.prepareStatement(sql);
                    stmt.setString(1, id);
                    ResultSet rs = stmt.executeQuery();

                    if (rs.next()) {
                        String name = rs.getString("employee_name");
                        String dept = rs.getString("department_name");
                        double basic = rs.getDouble("basic_salary");
                        double bonus = rs.getDouble("bonus");
                        double deduct = rs.getDouble("deductions");
                        double total = rs.getDouble("total_salary");

                        resultLabel.setText("<html>ID: " + id + "<br>Name: " + name + "<br>Department: " + dept + "<br>Basic: " + basic + "<br>Bonus: " + bonus + "<br>Deductions: " + deduct + "<br><b>Total: " + total + "</b></html>");
                        found = true;
                        break;
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
            if (!found) {
                resultLabel.setText("❌ Employee not found.");
            }
        });

        // Employee Management Panel
        JPanel empPanel = new JPanel(new GridLayout(5, 2, 5, 5));
        JTextField empId = new JTextField();
        JTextField empName = new JTextField();
        JComboBox<String> empDeptBox = new JComboBox<>(departments);
        JButton addUpdateBtn = new JButton("Add/Update Employee");
        JButton deleteBtn = new JButton("Delete Employee");
        JLabel empMessage = new JLabel("");

        empPanel.add(new JLabel("Employee ID:")); empPanel.add(empId);
        empPanel.add(new JLabel("Name:")); empPanel.add(empName);
        empPanel.add(new JLabel("Department Name:")); empPanel.add(empDeptBox);
        empPanel.add(addUpdateBtn); empPanel.add(deleteBtn);
        empPanel.add(empMessage);

        addUpdateBtn.addActionListener(e -> {
            try {
                int id = Integer.parseInt(empId.getText().trim());
                String name = empName.getText().trim();
                String deptName = (String) empDeptBox.getSelectedItem();

                String refDb;
                switch (deptName.toLowerCase()) {
                    case "hr" -> refDb = "hrpayrolldb";
                    case "it" -> refDb = "itpayrolldb";
                    case "finance" -> refDb = "financepayrolldb";
                    default -> throw new Exception("Invalid department");
                }

                int deptId = DBUtil.getDepartmentId(deptName, refDb);
                DBUtil.replicateEmployee(id, name, deptId);

                empMessage.setText("✅ Employee information added/updated.");
                empMessage.setForeground(Color.GREEN);
            } catch (Exception ex) {
                empMessage.setText("❌ Error: " + ex.getMessage());
                empMessage.setForeground(Color.RED);
            }
        });

        deleteBtn.addActionListener(e -> {
            try {
                int id = Integer.parseInt(empId.getText().trim());
                DBUtil.deleteEmployee(id);
                empMessage.setText("✅ Employee information deleted.");
                empMessage.setForeground(Color.GREEN);
            } catch (Exception ex) {
                empMessage.setText("❌ Error: " + ex.getMessage());
                empMessage.setForeground(Color.RED);
            }
        });

        // Employee List Panel
        JPanel listPanel = new JPanel(new BorderLayout());
        JButton refreshButton = new JButton("Refresh Employee List");
        JTable empTable = new JTable();
        JScrollPane scrollPane = new JScrollPane(empTable);

        listPanel.add(refreshButton, BorderLayout.NORTH);
        listPanel.add(scrollPane, BorderLayout.CENTER);

        refreshButton.addActionListener(e -> {
            String[] columnNames = {"Employee ID", "Employee Name", "Department ID", "Department Name"};
            DefaultTableModel model = new DefaultTableModel(columnNames, 0);
            Set<String> seenEmployees = new HashSet<>();

            String[] dbs = {"hrpayrolldb", "itpayrolldb", "financepayrolldb"};
            for (String db : dbs) {
                try (Connection conn = DBUtil.getConnection(db)) {
                    String sql = """
                SELECT e.employee_id, e.employee_name, d.department_id, d.department_name
                FROM employees e
                JOIN departments d ON e.department_id = d.department_id
            """;
                    PreparedStatement stmt = conn.prepareStatement(sql);
                    ResultSet rs = stmt.executeQuery();

                    while (rs.next()) {
                        int id = rs.getInt("employee_id");
                        String name = rs.getString("employee_name");
                        int deptId = rs.getInt("department_id");
                        String deptName = rs.getString("department_name");

                        String uniqueKey = id + "-" + name + "-" + deptId; // to avoid duplicates
                        if (!seenEmployees.contains(uniqueKey)) {
                            model.addRow(new Object[]{id, name, deptId, deptName});
                            seenEmployees.add(uniqueKey);
                        }
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }

            empTable.setModel(model);
        });

        // Add all panels to the tabbed pane
        tabbedPane.add("Submit Payroll", submitPanel);
        tabbedPane.add("Query Payroll", queryPanel);
        tabbedPane.add("Manage Employees", empPanel);
        tabbedPane.add("Employee List", listPanel);

        frame.getContentPane().add(tabbedPane);
        frame.setVisible(true);
    }
}
