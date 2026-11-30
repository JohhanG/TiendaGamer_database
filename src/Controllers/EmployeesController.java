package Controllers;

import Models.Employees;
import Models.EmployeesDao;
import Views.SystemView;

import java.awt.event.*;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;

public class EmployeesController implements ActionListener, MouseListener, KeyListener {

    private static final java.util.Locale LOCALE_CO = new java.util.Locale("es", "CO");

    private Employees employee;
    private EmployeesDao employeeDao;
    private SystemView views;
    private ReportsController reportsController;
    DefaultTableModel model;

    public EmployeesController(Employees employee, EmployeesDao employeeDao, SystemView views) {

        this.employee    = employee;
        this.employeeDao = employeeDao;
        this.views       = views;

        model = (DefaultTableModel) views.employees_table.getModel();

        views.btn_register_employee.addActionListener(this);
        views.btn_update_employee.addActionListener(this);
        views.btn_delete_employee.addActionListener(this);
        views.btn_cancel_employee.addActionListener(this);
        views.employees_table.addMouseListener(this);
        views.txt_search_employee.addKeyListener(this);

        // Formateo en vivo con puntos de miles al digitar el sueldo (ej. 1200000 -> 1.200.000)
        if (views.txt_employee_salary != null) {
            views.txt_employee_salary.addKeyListener(new KeyAdapter() {
                @Override
                public void keyReleased(KeyEvent e) {
                    if (!views.txt_employee_salary.isEditable()) return;
                    int code = e.getKeyCode();
                    if (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT
                            || code == KeyEvent.VK_HOME || code == KeyEvent.VK_END
                            || code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL) {
                        return;
                    }
                    formatSalaryFieldLive();
                }
            });
        }
    }

    public static String formatSalaryCurrency(double salary) {
        return String.format(LOCALE_CO, "$ %,.2f", salary);
    }

    public static String formatSalaryInput(double salary) {
        if (salary == Math.floor(salary)) {
            return String.format(LOCALE_CO, "%,.0f", salary);
        }
        return String.format(LOCALE_CO, "%,.2f", salary);
    }

    public static double parseSalary(String raw) throws NumberFormatException {
        if (raw == null) return 0.0;
        String clean = raw.trim().replace("$", "").replace(" ", "");
        if (clean.isEmpty()) return 0.0;

        if (clean.contains(",")) {
            // Formato colombiano/europeo: 1.200.000,50 -> 1200000.50
            clean = clean.replace(".", "").replace(",", ".");
        } else if (clean.contains(".")) {
            int firstDot = clean.indexOf('.');
            int lastDot = clean.lastIndexOf('.');
            String afterLast = clean.substring(lastDot + 1);
            // Si hay varios puntos (1.200.000) o exactamente 3 dígitos tras el punto (500.000), son miles
            if (firstDot != lastDot || afterLast.length() == 3) {
                clean = clean.replace(".", "");
            }
        }
        return Double.parseDouble(clean);
    }

    private void formatSalaryFieldLive() {
        String text = views.txt_employee_salary.getText();
        if (text == null || text.trim().isEmpty()) return;

        // Mantener solo dígitos y una coma decimal opcional
        StringBuilder digitsOnly = new StringBuilder();
        boolean hasComma = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isDigit(ch)) {
                digitsOnly.append(ch);
            } else if (ch == ',' && !hasComma) {
                hasComma = true;
                digitsOnly.append(',');
            }
        }

        String raw = digitsOnly.toString();
        if (raw.isEmpty()) {
            views.txt_employee_salary.setText("");
            return;
        }

        String intPart;
        String decPart = "";
        int commaIdx = raw.indexOf(',');
        if (commaIdx >= 0) {
            intPart = raw.substring(0, commaIdx);
            decPart = raw.substring(commaIdx);
            if (decPart.length() > 3) { // máximo 2 decimales (,XX)
                decPart = decPart.substring(0, 3);
            }
        } else {
            intPart = raw;
        }

        // Quitar ceros a la izquierda innecesarios (salvo "0")
        while (intPart.length() > 1 && intPart.charAt(0) == '0') {
            intPart = intPart.substring(1);
        }

        // Insertar puntos de miles en la parte entera
        StringBuilder formatted = new StringBuilder();
        int len = intPart.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                formatted.append('.');
            }
            formatted.append(intPart.charAt(i));
        }
        formatted.append(decPart);

        String result = formatted.toString();
        if (!result.equals(text)) {
            views.txt_employee_salary.setText(result);
            views.txt_employee_salary.setCaretPosition(result.length());
        }
    }

    public void setReportsController(ReportsController reportsController) {
        this.reportsController = reportsController;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == views.btn_register_employee) registerEmployee();
        if (e.getSource() == views.btn_update_employee)   updateEmployee();
        if (e.getSource() == views.btn_delete_employee)   deleteEmployee();
        if (e.getSource() == views.btn_cancel_employee)   cancelEmployee();
    }

    // =====================================
    // REGISTRAR — encripta contraseña con MD5
    // =====================================
    private void registerEmployee() {

        if (emptyFields()) {
            JOptionPane.showMessageDialog(null,
                    "Todos los campos son obligatorios (incluyendo la Identificación)");
            return;
        }

        int empId;
        try {
            empId = Integer.parseInt(views.txt_employee_id.getText().trim());
            if (empId <= 0) {
                JOptionPane.showMessageDialog(null,
                        "La identificación debe ser un número entero mayor a 0",
                        "Identificación Inválida",
                        JOptionPane.WARNING_MESSAGE);
                views.txt_employee_id.requestFocus();
                return;
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(null,
                    "La identificación debe ser un número entero válido",
                    "Identificación Inválida",
                    JOptionPane.WARNING_MESSAGE);
            views.txt_employee_id.requestFocus();
            return;
        }

        String rawPassword = "123456"; // Contraseña predeterminada para nuevos empleados
        if (views.txt_employee_password != null) {
            String p = String.valueOf(views.txt_employee_password.getPassword()).trim();
            if (!p.isEmpty()) rawPassword = p;
        }

        double salary = 0.0;
        try {
            salary = parseSalary(views.txt_employee_salary.getText());
        } catch (NumberFormatException ignored) {}

        employee.setId(empId);
        employee.setFull_name(views.txt_employee_fullname.getText().trim());
        employee.setUsername(views.txt_employee_username.getText().trim());
        employee.setAddress(views.txt_employee_address.getText().trim());
        employee.setTelephone(views.txt_employee_telephone.getText().trim());
        employee.setEmail(views.txt_employee_email.getText().trim());
        employee.setPassword(rawPassword); // ✅ el DAO la encripta
        employee.setRol(views.cmb_rol.getSelectedItem().toString());
        employee.setSalary(salary);

        if (employeeDao.registerEmployeeQuery(employee)) {
            boolean usedDefaultPass = views.txt_employee_password == null
                    || String.valueOf(views.txt_employee_password.getPassword()).trim().isEmpty();
            String msg = usedDefaultPass
                    ? "Empleado registrado con éxito.\nUsuario: " + employee.getUsername() + "\nContraseña inicial: " + rawPassword
                    : "Empleado registrado con éxito.\nUsuario: " + employee.getUsername();
            JOptionPane.showMessageDialog(null, msg);
            cleanFields();
            listAllEmployees();
            if (reportsController != null) {
                reportsController.loadEmployeeSalaries();
            }
        } else {
            JOptionPane.showMessageDialog(null,
                    "Error al registrar empleado");
        }
    }

    // =====================================
    // MODIFICAR — permite cambiar contraseña opcionalmente
    // =====================================
    private void updateEmployee() {

        if (views.txt_employee_id.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null,
                    "Selecciona un empleado primero");
            return;
        }

        double salary = 0.0;
        try {
            salary = parseSalary(views.txt_employee_salary.getText());
        } catch (NumberFormatException ignored) {}

        employee.setId(Integer.parseInt(
                views.txt_employee_id.getText().trim()));
        employee.setFull_name(
                views.txt_employee_fullname.getText().trim());
        employee.setUsername(
                views.txt_employee_username.getText().trim());
        employee.setAddress(
                views.txt_employee_address.getText().trim());
        employee.setTelephone(
                views.txt_employee_telephone.getText().trim());
        employee.setEmail(
                views.txt_employee_email.getText().trim());
        employee.setRol(
                views.cmb_rol.getSelectedItem().toString());
        employee.setSalary(salary);

        // ✅ Si escribió nueva contraseña la actualiza, si no la deja igual
        String newPassword = String.valueOf(
                views.txt_employee_password.getPassword()).trim();

        boolean dataOk = employeeDao.updateEmployeeQuery(employee);

        if (dataOk) {
            // ✅ Solo cambia contraseña si escribió algo
            if (!newPassword.isEmpty()) {
                employee.setPassword(newPassword);
                employeeDao.updateEmployeePassword(employee);
                JOptionPane.showMessageDialog(null,
                        "Empleado y contraseña actualizados correctamente");
            } else {
                JOptionPane.showMessageDialog(null,
                        "Empleado actualizado correctamente");
            }
            cleanFields();
            listAllEmployees();
            if (reportsController != null) {
                reportsController.loadEmployeeSalaries();
            }
        } else {
            JOptionPane.showMessageDialog(null,
                    "Error al actualizar empleado");
        }
    }

    // =====================================
    // ELIMINAR
    // =====================================
    private void deleteEmployee() {

        int row = views.employees_table.getSelectedRow();

        if (row == -1 || views.txt_employee_id.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null,
                    "Selecciona un empleado para eliminarlo");
            return;
        }

        String nombre = getSafeValue(row, 1);

        int confirm = JOptionPane.showConfirmDialog(
                null,
                "¿Estás seguro de que deseas eliminar al empleado \""
                        + nombre + "\"?\nEsta acción no se puede deshacer.",
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm != JOptionPane.YES_OPTION) return;

        int id = Integer.parseInt(
                views.txt_employee_id.getText().trim());

        if (employeeDao.deleteEmployeeQuery(id)) {
            JOptionPane.showMessageDialog(null,
                    "Empleado eliminado con éxito");
            cleanFields();
            listAllEmployees();
            if (reportsController != null) {
                reportsController.loadEmployeeSalaries();
            }
        } else {
            JOptionPane.showMessageDialog(null,
                    "Error al eliminar empleado");
        }
    }

    // =====================================
    // CANCELAR
    // =====================================
    private void cancelEmployee() {
        cleanFields();
    }

    // =====================================
    // LISTAR
    // =====================================
    public void listAllEmployees() {

        List<Employees> list = employeeDao.listEmployeesQuery(
                views.txt_search_employee.getText().trim());

        model.setRowCount(0);

        for (Employees emp : list) {
            model.addRow(new Object[]{
                emp.getId(),
                emp.getFull_name() != null ? emp.getFull_name() : "",
                emp.getUsername() != null ? emp.getUsername() : "",
                emp.getAddress() != null ? emp.getAddress() : "",
                emp.getTelephone() != null ? emp.getTelephone() : "",
                emp.getEmail() != null ? emp.getEmail() : "",
                emp.getRol() != null ? emp.getRol() : "",
                formatSalaryCurrency(emp.getSalary())
            });
        }
    }

    private String getSafeValue(int row, int col) {
        if (row < 0 || row >= model.getRowCount() || col < 0 || col >= model.getColumnCount()) {
            return "";
        }
        Object val = model.getValueAt(row, col);
        return val != null ? val.toString().trim() : "";
    }

    // =====================================
    // CLICK TABLA
    // =====================================
    @Override
    public void mouseClicked(MouseEvent e) {

        int row = views.employees_table.getSelectedRow();

        if (row >= 0) {
            views.txt_employee_id.setText(getSafeValue(row, 0));
            views.txt_employee_fullname.setText(getSafeValue(row, 1));
            views.txt_employee_username.setText(getSafeValue(row, 2));
            views.txt_employee_address.setText(getSafeValue(row, 3));
            views.txt_employee_telephone.setText(getSafeValue(row, 4));
            views.txt_employee_email.setText(getSafeValue(row, 5));
            
            String rol = getSafeValue(row, 6);
            if (!rol.isEmpty()) {
                String r = rol.toLowerCase().trim();
                if (r.contains("admin") || r.contains("gerente")) {
                    views.cmb_rol.setSelectedItem("Administrador");
                } else if (r.contains("compra")) {
                    views.cmb_rol.setSelectedItem("Jefe de Compras");
                } else if (r.contains("almacen") || r.contains("bodeg")) {
                    views.cmb_rol.setSelectedItem("Almacenista");
                } else if (r.contains("vendedor") || r.contains("cajero") || r.contains("auxiliar")) {
                    views.cmb_rol.setSelectedItem("Vendedor");
                } else {
                    views.cmb_rol.setSelectedItem(rol);
                }
            }

            String salaryStr = getSafeValue(row, 7);
            double parsedSal = 0.0;
            try {
                parsedSal = parseSalary(salaryStr);
            } catch (NumberFormatException ignored) {}
            views.txt_employee_salary.setText(formatSalaryCurrency(parsedSal));

            if (views.txt_employee_password != null) {
                views.txt_employee_password.setText("");
            }
            views.txt_employee_id.setEditable(false);
            views.txt_employee_salary.setEditable(false); // 🔒 El sueldo no se modifica aquí, se administra en Reportes -> Sueldos y Nómina
            views.txt_employee_salary.setToolTipText("Para modificar el sueldo, use el módulo de Reportes -> Sueldos y Nómina");
            views.btn_register_employee.setEnabled(false);
        }
    }

    // =====================================
    // BUSCADOR
    // =====================================
    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getSource() == views.txt_search_employee) {
            listAllEmployees();
        }
    }

    // =====================================
    // HELPERS
    // =====================================
    private boolean emptyFields() {
        return views.txt_employee_id.getText().trim().isEmpty()
                || views.txt_employee_fullname.getText().trim().isEmpty()
                || views.txt_employee_username.getText().trim().isEmpty()
                || views.txt_employee_address.getText().trim().isEmpty()
                || views.txt_employee_telephone.getText().trim().isEmpty()
                || views.txt_employee_email.getText().trim().isEmpty();
    }

    public void cleanFields() {
        views.txt_employee_id.setText("");
        views.txt_employee_fullname.setText("");
        views.txt_employee_username.setText("");
        views.txt_employee_address.setText("");
        views.txt_employee_telephone.setText("");
        views.txt_employee_email.setText("");
        if (views.txt_employee_password != null) {
            views.txt_employee_password.setText("");
        }
        views.txt_employee_salary.setText("");
        if (views.cmb_rol.getItemCount() > 0)
            views.cmb_rol.setSelectedIndex(0);
        views.txt_employee_id.setEditable(true);
        views.txt_employee_salary.setEditable(true); // ✅ Habilitado para ingresar sueldo inicial al registrar un nuevo empleado
        views.txt_employee_salary.setToolTipText(null);
        views.btn_register_employee.setEnabled(true);
    }

    @Override public void mousePressed(MouseEvent e)  {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e)  {}
    @Override public void mouseExited(MouseEvent e)   {}
    @Override public void keyTyped(KeyEvent e)        {}
    @Override public void keyPressed(KeyEvent e)      {}
}