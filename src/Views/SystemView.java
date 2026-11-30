/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package Views;

/**
 *
 * @author Richa
 */
public class SystemView extends javax.swing.JFrame {

    private static final java.util.logging.Logger logger =
            java.util.logging.Logger.getLogger(SystemView.class.getName());
    private Models.Employees loggedEmployee;

    /**
     * Creates new form SystemView
     * Recibe el empleado logueado para navegación y control de permisos
     */
    public SystemView(Models.Employees loggedEmployee) {
        this.loggedEmployee = loggedEmployee;
        txt_employee_salary = new javax.swing.JTextField();
        txt_employee_salary.setFont(new java.awt.Font("Tahoma", 1, 12));
        initComponents();
        setupReportsModule();
        setupKardexModule();
        setupProductPhotoPanel();
        setupModernButtonsAndLayouts();
        setupModernMenu();
        Menu.setName("Menu");       // proteger color del menú
        Cabecera.setName("Cabecera");  // proteger color del header
        Logo.setName("Logo");          // proteger logo
        setSize(1208, 680);
        setResizable(false);
        setTitle("Panel de Administracion");
        setLocationRelativeTo(null);

        // NOMBRE, ROL Y FOTO EN EL HEADER
        setupHeaderProfile();

        // =========================================================
        // AGREGAR COLUMNA "ESTADO" A LAS TABLAS DE VENTAS Y COMPRAS
        // =========================================================
        // Reemplazamos el modelo completo (no solo addColumn) porque el
        // modelo generado por NetBeans trae un arreglo interno de tamaño
        // fijo (canEdit[]) para isCellEditable() que no se actualiza al
        // usar addColumn(), y provoca ArrayIndexOutOfBoundsException al
        // hacer clic en una columna nueva.
        replaceModelWithSafeVersion(sales_table, "Estado");
        replaceModelWithSafeVersion(purchases_table, "Estado");
        replaceModelWithSafeVersion(employees_table, "Sueldo");
        disableTableColumnReordering();
        setupModernTablesStyle();

        // MODELOS
        Models.Employees employee          = new Models.Employees();
        Models.EmployeesDao employeesDao   = new Models.EmployeesDao();
        Models.Suppliers supplier          = new Models.Suppliers();
        Models.SuppliersDao suppliersDao   = new Models.SuppliersDao();
        Models.Categories category         = new Models.Categories();
        Models.CategoriesDao categoryDao   = new Models.CategoriesDao();
        Models.Products product            = new Models.Products();
        Models.ProductsDao productsDao     = new Models.ProductsDao();
        Models.Sales sale                  = new Models.Sales();
        Models.SalesDao salesDao           = new Models.SalesDao();
        Models.Purchases purchase          = new Models.Purchases();
        Models.PurchasesDao purchaseDao    = new Models.PurchasesDao();
        Models.Customers customer          = new Models.Customers();
        Models.CustomersDao customersDao   = new Models.CustomersDao();

        // MODELOS KARDEX
        Models.Kardex kardex               = new Models.Kardex();
        Models.KardexDao kardexDao         = new Models.KardexDao();

        // SETTINGS PRIMERO (controla visibilidad por rol)
        Controllers.SettingsControllers setting =
                new Controllers.SettingsControllers(this, loggedEmployee);

        // CONTROLLERS
        Controllers.EmployeesController employeeController =
                new Controllers.EmployeesController(employee, employeesDao, this);

        Controllers.SuppliersController supplierController =
                new Controllers.SuppliersController(supplier, suppliersDao, this);

        Controllers.CategoriesController categoryController =
                new Controllers.CategoriesController(category, categoryDao, this);

        Controllers.ProductsController productController =
                new Controllers.ProductsController(product, productsDao, this, setting);

        Controllers.CustomersController customerController =
                new Controllers.CustomersController(customer, customersDao, this);

        Controllers.SalesController salesController =
                new Controllers.SalesController(sale, salesDao, this, loggedEmployee, productController);

        // PurchasesController recibe productController para poder refrescar
        // la tabla/stock de Productos justo después de comprar.
        Controllers.PurchasesController purchasesController =
                new Controllers.PurchasesController(purchase, purchaseDao, this, loggedEmployee, productController);

        // KARDEX CONTROLLER
        Controllers.KardexController kardexController =
                new Controllers.KardexController(kardexDao, this, loggedEmployee, productController, setting);
        this.kardexController = kardexController;

        // REPORTES
        // ✅ CORREGIDO: ReportsController ahora también recibe productController,
        // loggedEmployee y employeeController para control de acceso y actualización de nómina.
        Controllers.ReportsController reportsController =
                new Controllers.ReportsController(this, productController, loggedEmployee, employeeController);
        employeeController.setReportsController(reportsController);

        // ==============================================================
        // NAVEGACIÓN INSTANTÁNEA & REFRESCO SEGURO EN HILO EDT (SWING)
        // Precalienta la conexión BD en segundo plano y actualiza las tablas
        // estrictamente en el Event Dispatch Thread para evitar
        // ArrayIndexOutOfBoundsException al repintar JTable.
        // ==============================================================
        final java.util.concurrent.ExecutorService tabRefreshExecutor = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "TabAsyncRefreshThread");
            t.setDaemon(true);
            return t;
        });

        final long[] lastTabRefreshTime = new long[15];

        jTabbedPane1.addChangeListener(e -> {
            int selected = jTabbedPane1.getSelectedIndex();
            long now = System.currentTimeMillis();

            // Si la pestaña ya fue actualizada en los últimos 3 segundos, no repetir consulta de red
            int tabKey = Math.max(0, Math.min(selected, 14));
            if (now - lastTabRefreshTime[tabKey] < 3000) {
                return;
            }
            lastTabRefreshTime[tabKey] = now;

            // Asegurar conexión en segundo plano y refrescar Swing siempre en el EDT
            tabRefreshExecutor.submit(() -> {
                try {
                    new Models.ConnectionMySQL().getConnection();
                } catch (Exception ignore) {
                }
                javax.swing.SwingUtilities.invokeLater(() -> {
                    try {
                        if (selected == Controllers.SettingsControllers.TAB_PRODUCTS) {
                            productController.refreshTable();
                        } else if (selected == Controllers.SettingsControllers.TAB_PURCHASES) {
                            purchasesController.loadSuppliers();
                        } else if (selected == Controllers.SettingsControllers.TAB_CUSTOMERS) {
                            customerController.refreshTable();
                        } else if (selected == Controllers.SettingsControllers.TAB_EMPLOYEES && setting.isAdmin()) {
                            employeeController.listAllEmployees();
                        } else if (selected == Controllers.SettingsControllers.TAB_SUPPLIERS) {
                            supplierController.listAllSuppliers();
                        } else if (selected == Controllers.SettingsControllers.TAB_CATEGORIES) {
                            categoryController.listAllCategories();
                        } else if (selected == Controllers.SettingsControllers.TAB_REPORTS) {
                            reportsController.loadSales();
                            reportsController.loadPurchases();
                            reportsController.loadEmployeeSalaries();
                        } else if (selected == Controllers.SettingsControllers.TAB_KARDEX) {
                            kardexController.cargarTablaKardex();
                        }
                    } catch (Exception ex) {
                        System.err.println("Aviso en actualización de pestaña: " + ex.getMessage());
                    }
                });
            });
        });

        // ==============================================================
        // CARGA INICIAL EN SEGUNDO PLANO + ACTUALIZACIÓN SEGURA EN EDT
        // La ventana se abre de inmediato (0 ms) sin bloquear la interfaz
        // ==============================================================
        tabRefreshExecutor.submit(() -> {
            try {
                // Precalentar conexión (maneja el failover Nube -> Local sin congelar la UI)
                new Models.ConnectionMySQL().getConnection();
            } catch (Exception ignore) {
            }

            // 1. Cargar con máxima prioridad lo que el usuario está viendo según su rol:
            javax.swing.SwingUtilities.invokeLater(() -> {
                try {
                    if (setting.isJefeCompras()) {
                        purchasesController.loadSuppliers();
                    } else if (setting.isAlmacenista()) {
                        kardexController.cargarTablaKardex();
                    } else if (!setting.isVendedor()) {
                        productController.loadCategories();
                        productController.refreshTable();
                    }
                } catch (Exception ex) {
                    System.err.println("Aviso en carga inicial prioritaria: " + ex.getMessage());
                }
            });

            // 2. Precargar el resto de módulos uno a uno en el EDT para no bloquear clics del usuario
            Runnable[] preloadTasks = new Runnable[] {
                () -> categoryController.listAllCategories(),
                () -> { if (setting.isAdmin()) employeeController.listAllEmployees(); },
                () -> { if (setting.isAdmin()) supplierController.listAllSuppliers(); },
                () -> customerController.refreshTable(),
                () -> { if (!setting.isJefeCompras()) purchasesController.loadSuppliers(); },
                () -> { if (!setting.isAlmacenista()) kardexController.cargarTablaKardex(); }
            };
            for (Runnable task : preloadTasks) {
                javax.swing.SwingUtilities.invokeLater(() -> {
                    try {
                        task.run();
                    } catch (Exception ex) {
                        System.err.println("Aviso en precarga de módulo: " + ex.getMessage());
                    }
                });
            }
        });

        // =============================================
        // TOGGLE MODO OSCURO — en panel Configuraciones
        // =============================================
        javax.swing.JLabel lblTheme = new javax.swing.JLabel("Tema de la aplicación:");
        lblTheme.setFont(new java.awt.Font("Tahoma", 1, 14));

        Views.ToggleSwitch toggleTheme = new Views.ToggleSwitch();

        javax.swing.JLabel lblThemeDesc = new javax.swing.JLabel("Claro");
        lblThemeDesc.setFont(new java.awt.Font("Tahoma", 0, 13));

        toggleTheme.setOnToggle(() -> {
            boolean dark = toggleTheme.isDarkMode();
            Views.ThemeManager.apply(this, dark);
            lblThemeDesc.setText(dark ? "Oscuro" : "Claro");
        });

        // Agregar al panel de configuraciones (jPanel14)
        jPanel14.add(lblTheme,
                new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 430, 220, 30));
        jPanel14.add(toggleTheme,
                new org.netbeans.lib.awtextra.AbsoluteConstraints(270, 430, 70, 34));
        jPanel14.add(lblThemeDesc,
                new org.netbeans.lib.awtextra.AbsoluteConstraints(355, 435, 80, 25));

        // Iniciar el Timer de Inactividad
        startSessionTimer(loggedEmployee);

        this.repaint();
    }

    // =========================================================
    // Reemplaza el modelo de una tabla por uno limpio, sin el
    // arreglo canEdit desactualizado que trae el modelo generado
    // por NetBeans. Si la tabla ya tiene una columna con el nombre
    // indicado, no hace nada (evita duplicarla).
    // =========================================================
    private void replaceModelWithSafeVersion(javax.swing.JTable table, String extraColumnName) {
        javax.swing.table.DefaultTableModel oldModel =
                (javax.swing.table.DefaultTableModel) table.getModel();

        // Revisar si la columna ya existe (por nombre)
        for (int i = 0; i < oldModel.getColumnCount(); i++) {
            if (extraColumnName.equals(oldModel.getColumnName(i))) {
                extraColumnName = null; // ya existe, no la dupliques
                break;
            }
        }

        java.util.Vector<String> columnNames = new java.util.Vector<>();
        for (int i = 0; i < oldModel.getColumnCount(); i++) {
            columnNames.add(oldModel.getColumnName(i));
        }
        if (extraColumnName != null) {
            columnNames.add(extraColumnName);
        }

        javax.swing.table.DefaultTableModel newModel =
                new javax.swing.table.DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // tabla de solo lectura, sin importar la columna
            }
        };

        table.setModel(newModel);
        if (table.getTableHeader() != null) {
            table.getTableHeader().setReorderingAllowed(false);
        }
    }

    /**
     * Desactiva el arrastre y reordenamiento de columnas en todas las tablas del sistema,
     * garantizando que el orden de las columnas se mantenga siempre fijo.
     */
    public void disableTableColumnReordering() {
        javax.swing.JTable[] allTables = {
            products_table, purchases_table, sales_table, custormers_table,
            employees_table, suppliers_table, categories_table,
            table_all_purchases, table_all_sales, table_employee_salaries,
            kardex_table
        };
        for (javax.swing.JTable table : allTables) {
            if (table != null && table.getTableHeader() != null) {
                table.getTableHeader().setReorderingAllowed(false);
            }
        }
    }

    private javax.swing.Timer sessionTimer;

    private void startSessionTimer(Models.Employees loggedEmployee) {
        int FIFTEEN_MINUTES = 15 * 60 * 1000; // 15 minutos en ms

        sessionTimer = new javax.swing.Timer(FIFTEEN_MINUTES, e -> {
            int option = javax.swing.JOptionPane.showConfirmDialog(
                    this,
                    "Tu sesión ha expirado por inactividad.\n¿Deseas continuar?",
                    "Sesión expirada",
                    javax.swing.JOptionPane.YES_NO_OPTION,
                    javax.swing.JOptionPane.WARNING_MESSAGE
            );

            if (option == javax.swing.JOptionPane.YES_OPTION) {
                // ✅ Reinicia el timer
                sessionTimer.restart();
            } else {
                // ✅ Cerrar sesión
                Models.EmployeesDao dao = new Models.EmployeesDao();
                dao.logActivity(loggedEmployee.getId(), "Cierre de sesión por inactividad");
                sessionTimer.stop();
                dispose();
                Views.LoginView loginView = new Views.LoginView();
                loginView.setVisible(true);
            }
        });

        sessionTimer.setRepeats(false);
        sessionTimer.start();

        // ✅ Reiniciar timer con cualquier click o tecla
        java.awt.event.AWTEventListener activityListener =
                event -> {
                    if (sessionTimer != null) sessionTimer.restart();
                };

        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(
                activityListener,
                java.awt.AWTEvent.MOUSE_EVENT_MASK
                | java.awt.AWTEvent.KEY_EVENT_MASK
        );
    }
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane3 = new javax.swing.JScrollPane();
        jTable2 = new javax.swing.JTable();
        Menu = new javax.swing.JPanel();
        jPanelProducts = new javax.swing.JPanel();
        jLabelProducts = new javax.swing.JLabel();
        jPanelPurchases = new javax.swing.JPanel();
        jLabelPurchases = new javax.swing.JLabel();
        jPanelCustomers = new javax.swing.JPanel();
        jLabelCustomers = new javax.swing.JLabel();
        jPanelEmployees = new javax.swing.JPanel();
        jLabelEmployees = new javax.swing.JLabel();
        jPanelSupplimers = new javax.swing.JPanel();
        jLabelSupplimers = new javax.swing.JLabel();
        jPanelCategories = new javax.swing.JPanel();
        jLabelCategories = new javax.swing.JLabel();
        jPanelReports = new javax.swing.JPanel();
        jLabelReports = new javax.swing.JLabel();
        jPanelSettings = new javax.swing.JPanel();
        jLabelSettings = new javax.swing.JLabel();
        jPanelSales = new javax.swing.JPanel();
        jLabelSales = new javax.swing.JLabel();
        Logo = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        Cabecera = new javax.swing.JPanel();
        btn_photo = new javax.swing.JButton();
        btn_LoginOut = new javax.swing.JButton();
        jLabel64 = new javax.swing.JLabel();
        jLabel65 = new javax.swing.JLabel();
        jLabel63 = new javax.swing.JLabel();
        jLabel67 = new javax.swing.JLabel();
        jTabbedPane1 = new javax.swing.JTabbedPane();
        jPanel5 = new javax.swing.JPanel();
        jPanel4 = new javax.swing.JPanel();
        jLabel10 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jLabel12 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        txt_purchase_product_code = new javax.swing.JTextField();
        txt_purchase_product_name = new javax.swing.JTextField();
        txt_purchase_amount = new javax.swing.JTextField();
        cmb_purchase_supplier = new javax.swing.JComboBox<>();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        jLabel16 = new javax.swing.JLabel();
        jLabel17 = new javax.swing.JLabel();
        txt_purchase_price = new javax.swing.JTextField();
        txt_purchase_subtotal = new javax.swing.JTextField();
        txt_purchase_id = new javax.swing.JTextField();
        txt_purchase_total_to_pay = new javax.swing.JTextField();
        btn_add_product_to_buy = new javax.swing.JButton();
        btn_confirm_purchase = new javax.swing.JButton();
        btn_remove_purchase = new javax.swing.JButton();
        btn_new_purchase = new javax.swing.JButton();
        jScrollPane1 = new javax.swing.JScrollPane();
        purchases_table = new javax.swing.JTable();
        jPanel16 = new javax.swing.JPanel();
        jPanel17 = new javax.swing.JPanel();
        jLabel52 = new javax.swing.JLabel();
        jLabel53 = new javax.swing.JLabel();
        jLabel54 = new javax.swing.JLabel();
        jLabel55 = new javax.swing.JLabel();
        jLabel56 = new javax.swing.JLabel();
        jLabel57 = new javax.swing.JLabel();
        jLabel58 = new javax.swing.JLabel();
        jLabel59 = new javax.swing.JLabel();
        jLabel60 = new javax.swing.JLabel();
        jLabel61 = new javax.swing.JLabel();
        txt_sale_product_code = new javax.swing.JTextField();
        txt_sale_product_name = new javax.swing.JTextField();
        txt_sale_quantity = new javax.swing.JTextField();
        txt_sale_customer_id = new javax.swing.JTextField();
        txt_sale_total_to_pay = new javax.swing.JTextField();
        txt_sale_product_id = new javax.swing.JTextField();
        txt_sale_price = new javax.swing.JTextField();
        txt_sale_subtotal = new javax.swing.JTextField();
        txt_sale_stock = new javax.swing.JTextField();
        txt_sale_customer_name = new javax.swing.JTextField();
        btn_add_product_sale = new javax.swing.JButton();
        btn_confirm_sale = new javax.swing.JButton();
        btn_remove_sale = new javax.swing.JButton();
        btn_new_sale = new javax.swing.JButton();
        jScrollPane10 = new javax.swing.JScrollPane();
        sales_table = new javax.swing.JTable();
        jPanel6 = new javax.swing.JPanel();
        jPanel10 = new javax.swing.JPanel();
        jLabel18 = new javax.swing.JLabel();
        jLabel19 = new javax.swing.JLabel();
        jLabel20 = new javax.swing.JLabel();
        jLabel21 = new javax.swing.JLabel();
        jLabel22 = new javax.swing.JLabel();
        txt_customer_id = new javax.swing.JTextField();
        txt_customer_fullname = new javax.swing.JTextField();
        txt_customer_address = new javax.swing.JTextField();
        txt_customer_telephone = new javax.swing.JTextField();
        txt_customer_email = new javax.swing.JTextField();
        btn_register_customer = new javax.swing.JButton();
        btn_update_customer = new javax.swing.JButton();
        btn_delete_customer = new javax.swing.JButton();
        btn_cancel_customer = new javax.swing.JButton();
        jLabel23 = new javax.swing.JLabel();
        txt_search_customers = new javax.swing.JTextField();
        jScrollPane4 = new javax.swing.JScrollPane();
        custormers_table = new javax.swing.JTable();
        jPanel1 = new javax.swing.JPanel();
        jPanel7 = new javax.swing.JPanel();
        jLabel24 = new javax.swing.JLabel();
        jLabel25 = new javax.swing.JLabel();
        jLabel26 = new javax.swing.JLabel();
        jLabel27 = new javax.swing.JLabel();
        jLabel28 = new javax.swing.JLabel();
        jLabel29 = new javax.swing.JLabel();
        jLabel30 = new javax.swing.JLabel();
        jLabel31 = new javax.swing.JLabel();
        txt_employee_id = new javax.swing.JTextField();
        txt_employee_fullname = new javax.swing.JTextField();
        txt_employee_username = new javax.swing.JTextField();
        cmb_rol = new javax.swing.JComboBox<>();
        txt_employee_address = new javax.swing.JTextField();
        txt_employee_telephone = new javax.swing.JTextField();
        txt_employee_email = new javax.swing.JTextField();
        txt_employee_password = new javax.swing.JPasswordField();
        txt_employee_salary = new javax.swing.JTextField();
        btn_register_employee = new javax.swing.JButton();
        btn_update_employee = new javax.swing.JButton();
        btn_delete_employee = new javax.swing.JButton();
        btn_cancel_employee = new javax.swing.JButton();
        jLabel32 = new javax.swing.JLabel();
        txt_search_employee = new javax.swing.JTextField();
        jScrollPane5 = new javax.swing.JScrollPane();
        employees_table = new javax.swing.JTable();
        jPanel2 = new javax.swing.JPanel();
        jPanel8 = new javax.swing.JPanel();
        jLabel33 = new javax.swing.JLabel();
        jLabel34 = new javax.swing.JLabel();
        jLabel35 = new javax.swing.JLabel();
        jLabel36 = new javax.swing.JLabel();
        jLabel37 = new javax.swing.JLabel();
        jLabel38 = new javax.swing.JLabel();
        jLabel39 = new javax.swing.JLabel();
        txt_supplier_name = new javax.swing.JTextField();
        txt_supplier_addres = new javax.swing.JTextField();
        txt_supplier_telephone = new javax.swing.JTextField();
        txt_supplier_email = new javax.swing.JTextField();
        txt_supplier_description = new javax.swing.JTextField();
        cmb_supplier_city = new javax.swing.JComboBox<>();
        txt_supplier_id = new javax.swing.JTextField();
        btn_register_supplier = new javax.swing.JButton();
        btn_update_supplier = new javax.swing.JButton();
        btn_delete_supplier = new javax.swing.JButton();
        btn_cancel_supplier = new javax.swing.JButton();
        jLabel40 = new javax.swing.JLabel();
        txt_search_supplier = new javax.swing.JTextField();
        jScrollPane6 = new javax.swing.JScrollPane();
        suppliers_table = new javax.swing.JTable();
        jPanel11 = new javax.swing.JPanel();
        jPanel12 = new javax.swing.JPanel();
        jLabel41 = new javax.swing.JLabel();
        jLabel42 = new javax.swing.JLabel();
        txt_category_id = new javax.swing.JTextField();
        txt_category_name = new javax.swing.JTextField();
        btn_register_category = new javax.swing.JButton();
        btn_update_category = new javax.swing.JButton();
        btn_delete_category = new javax.swing.JButton();
        jLabel43 = new javax.swing.JLabel();
        txt_search_category = new javax.swing.JTextField();
        jScrollPane7 = new javax.swing.JScrollPane();
        categories_table = new javax.swing.JTable();
        jPanel13 = new javax.swing.JPanel();
        jLabel44 = new javax.swing.JLabel();
        jScrollPane8 = new javax.swing.JScrollPane();
        table_all_purchases = new javax.swing.JTable();
        jLabel62 = new javax.swing.JLabel();
        jScrollPane9 = new javax.swing.JScrollPane();
        table_all_sales = new javax.swing.JTable();
        jPanel14 = new javax.swing.JPanel();
        jPanel15 = new javax.swing.JPanel();
        jLabel45 = new javax.swing.JLabel();
        jLabel46 = new javax.swing.JLabel();
        jLabel47 = new javax.swing.JLabel();
        jLabel48 = new javax.swing.JLabel();
        jLabel49 = new javax.swing.JLabel();
        jLabel50 = new javax.swing.JLabel();
        jLabel51 = new javax.swing.JLabel();
        txt_id_profile = new javax.swing.JTextField();
        txt_name_profile = new javax.swing.JTextField();
        txt_address_profile = new javax.swing.JTextField();
        txt_phone_profile = new javax.swing.JTextField();
        txt_email_profile = new javax.swing.JTextField();
        txt_password_modify = new javax.swing.JPasswordField();
        txt_password_modify_confirm = new javax.swing.JPasswordField();
        btn_modify_data = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        jPanel9 = new javax.swing.JPanel();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        txt_product_code = new javax.swing.JTextField();
        txt_product_name = new javax.swing.JTextField();
        txt_product_unit_price = new javax.swing.JTextField();
        txt_product_description = new javax.swing.JTextField();
        txt_product_id = new javax.swing.JTextField();
        cmd_categories = new javax.swing.JComboBox<>();
        btn_register_product = new javax.swing.JButton();
        btn_update_product = new javax.swing.JButton();
        btn_delete_product = new javax.swing.JButton();
        btn_cancel_product = new javax.swing.JButton();
        btn_activate_product = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        products_table = new javax.swing.JTable();
        jLabel9 = new javax.swing.JLabel();
        txt_search_product = new javax.swing.JTextField();

        jTable2.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jScrollPane3.setViewportView(jTable2);

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        Menu.setBackground(new java.awt.Color(153, 153, 255));
        Menu.setAutoscrolls(true);
        Menu.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanelProducts.setBackground(new java.awt.Color(153, 153, 255));

        jLabelProducts.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelProducts.setForeground(new java.awt.Color(255, 255, 255));
        jLabelProducts.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/comercio-electronico.png"))); // NOI18N
        jLabelProducts.setText("Productos");

        javax.swing.GroupLayout jPanelProductsLayout = new javax.swing.GroupLayout(jPanelProducts);
        jPanelProducts.setLayout(jPanelProductsLayout);
        jPanelProductsLayout.setHorizontalGroup(
            jPanelProductsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelProductsLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelProducts)
                .addContainerGap(53, Short.MAX_VALUE))
        );
        jPanelProductsLayout.setVerticalGroup(
            jPanelProductsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelProductsLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabelProducts, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        Menu.add(jPanelProducts, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 10, 200, 40));

        jPanelPurchases.setBackground(new java.awt.Color(153, 153, 255));

        jLabelPurchases.setBackground(new java.awt.Color(18, 45, 61));
        jLabelPurchases.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelPurchases.setForeground(new java.awt.Color(255, 255, 255));
        jLabelPurchases.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/tienda-online.png"))); // NOI18N
        jLabelPurchases.setText("Compras");

        javax.swing.GroupLayout jPanelPurchasesLayout = new javax.swing.GroupLayout(jPanelPurchases);
        jPanelPurchases.setLayout(jPanelPurchasesLayout);
        jPanelPurchasesLayout.setHorizontalGroup(
            jPanelPurchasesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanelPurchasesLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelPurchases, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(40, 40, 40))
        );
        jPanelPurchasesLayout.setVerticalGroup(
            jPanelPurchasesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelPurchasesLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabelPurchases, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        Menu.add(jPanelPurchases, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 70, 200, 40));

        jPanelCustomers.setBackground(new java.awt.Color(153, 153, 255));

        jLabelCustomers.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelCustomers.setForeground(new java.awt.Color(255, 255, 255));
        jLabelCustomers.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/nueva-cuenta.png"))); // NOI18N
        jLabelCustomers.setText("Clientes");

        javax.swing.GroupLayout jPanelCustomersLayout = new javax.swing.GroupLayout(jPanelCustomers);
        jPanelCustomers.setLayout(jPanelCustomersLayout);
        jPanelCustomersLayout.setHorizontalGroup(
            jPanelCustomersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelCustomersLayout.createSequentialGroup()
                .addGap(38, 38, 38)
                .addComponent(jLabelCustomers, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(52, Short.MAX_VALUE))
        );
        jPanelCustomersLayout.setVerticalGroup(
            jPanelCustomersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanelCustomersLayout.createSequentialGroup()
                .addGap(0, 8, Short.MAX_VALUE)
                .addComponent(jLabelCustomers))
        );

        Menu.add(jPanelCustomers, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 180, 200, 40));

        jPanelEmployees.setBackground(new java.awt.Color(153, 153, 255));

        jLabelEmployees.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelEmployees.setForeground(new java.awt.Color(255, 255, 255));
        jLabelEmployees.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/contratacion.png"))); // NOI18N
        jLabelEmployees.setText("Empleados");

        javax.swing.GroupLayout jPanelEmployeesLayout = new javax.swing.GroupLayout(jPanelEmployees);
        jPanelEmployees.setLayout(jPanelEmployeesLayout);
        jPanelEmployeesLayout.setHorizontalGroup(
            jPanelEmployeesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelEmployeesLayout.createSequentialGroup()
                .addGap(41, 41, 41)
                .addComponent(jLabelEmployees, javax.swing.GroupLayout.DEFAULT_SIZE, 153, Short.MAX_VALUE)
                .addContainerGap())
        );
        jPanelEmployeesLayout.setVerticalGroup(
            jPanelEmployeesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelEmployeesLayout.createSequentialGroup()
                .addComponent(jLabelEmployees)
                .addGap(0, 8, Short.MAX_VALUE))
        );

        Menu.add(jPanelEmployees, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 240, 200, 40));

        jPanelSupplimers.setBackground(new java.awt.Color(153, 153, 255));

        jLabelSupplimers.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelSupplimers.setForeground(new java.awt.Color(255, 255, 255));
        jLabelSupplimers.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/proveedores.png"))); // NOI18N
        jLabelSupplimers.setText("Proveedores");

        javax.swing.GroupLayout jPanelSupplimersLayout = new javax.swing.GroupLayout(jPanelSupplimers);
        jPanelSupplimers.setLayout(jPanelSupplimersLayout);
        jPanelSupplimersLayout.setHorizontalGroup(
            jPanelSupplimersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelSupplimersLayout.createSequentialGroup()
                .addGap(37, 37, 37)
                .addComponent(jLabelSupplimers)
                .addContainerGap(40, Short.MAX_VALUE))
        );
        jPanelSupplimersLayout.setVerticalGroup(
            jPanelSupplimersLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jLabelSupplimers, javax.swing.GroupLayout.DEFAULT_SIZE, 40, Short.MAX_VALUE)
        );

        Menu.add(jPanelSupplimers, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 290, 200, 40));

        jPanelCategories.setBackground(new java.awt.Color(153, 153, 255));

        jLabelCategories.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelCategories.setForeground(new java.awt.Color(255, 255, 255));
        jLabelCategories.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/subcarpeta.png"))); // NOI18N
        jLabelCategories.setText("Categorias");

        javax.swing.GroupLayout jPanelCategoriesLayout = new javax.swing.GroupLayout(jPanelCategories);
        jPanelCategories.setLayout(jPanelCategoriesLayout);
        jPanelCategoriesLayout.setHorizontalGroup(
            jPanelCategoriesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelCategoriesLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelCategories, javax.swing.GroupLayout.PREFERRED_SIZE, 126, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(34, Short.MAX_VALUE))
        );
        jPanelCategoriesLayout.setVerticalGroup(
            jPanelCategoriesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelCategoriesLayout.createSequentialGroup()
                .addComponent(jLabelCategories, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 2, Short.MAX_VALUE))
        );

        Menu.add(jPanelCategories, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 350, 200, 40));

        jPanelReports.setBackground(new java.awt.Color(153, 153, 255));

        jLabelReports.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelReports.setForeground(new java.awt.Color(255, 255, 255));
        jLabelReports.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/grafico-de-barras.png"))); // NOI18N
        jLabelReports.setText("Reportes");

        javax.swing.GroupLayout jPanelReportsLayout = new javax.swing.GroupLayout(jPanelReports);
        jPanelReports.setLayout(jPanelReportsLayout);
        jPanelReportsLayout.setHorizontalGroup(
            jPanelReportsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelReportsLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelReports, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(45, Short.MAX_VALUE))
        );
        jPanelReportsLayout.setVerticalGroup(
            jPanelReportsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jLabelReports, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        Menu.add(jPanelReports, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 410, 200, 40));

        jPanelSettings.setBackground(new java.awt.Color(153, 153, 255));

        jLabelSettings.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelSettings.setForeground(new java.awt.Color(255, 255, 255));
        jLabelSettings.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/configuraciones-web.png"))); // NOI18N
        jLabelSettings.setText("Configuraciones ");

        javax.swing.GroupLayout jPanelSettingsLayout = new javax.swing.GroupLayout(jPanelSettings);
        jPanelSettings.setLayout(jPanelSettingsLayout);
        jPanelSettingsLayout.setHorizontalGroup(
            jPanelSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelSettingsLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelSettings)
                .addContainerGap(9, Short.MAX_VALUE))
        );
        jPanelSettingsLayout.setVerticalGroup(
            jPanelSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jLabelSettings, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        Menu.add(jPanelSettings, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 470, 200, 40));

        jPanelSales.setBackground(new java.awt.Color(153, 153, 255));

        jLabelSales.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabelSales.setForeground(new java.awt.Color(255, 255, 255));
        jLabelSales.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/ventas.png"))); // NOI18N
        jLabelSales.setText("Ventas");

        javax.swing.GroupLayout jPanelSalesLayout = new javax.swing.GroupLayout(jPanelSales);
        jPanelSales.setLayout(jPanelSalesLayout);
        jPanelSalesLayout.setHorizontalGroup(
            jPanelSalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanelSalesLayout.createSequentialGroup()
                .addGap(40, 40, 40)
                .addComponent(jLabelSales, javax.swing.GroupLayout.DEFAULT_SIZE, 154, Short.MAX_VALUE)
                .addContainerGap())
        );
        jPanelSalesLayout.setVerticalGroup(
            jPanelSalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanelSalesLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabelSales, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        jLabelSales.getAccessibleContext().setAccessibleName("   Ventas");

        Menu.add(jPanelSales, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 130, 200, 35));

        getContentPane().add(Menu, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 110, 200, 590));

        Logo.setBackground(new java.awt.Color(255, 255, 255));
        Logo.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/almohadilla-de-juego.png"))); // NOI18N
        Logo.add(jLabel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 200, 110));

        getContentPane().add(Logo, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 200, 100));

        Cabecera.setBackground(new java.awt.Color(153, 153, 255));
        Cabecera.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        btn_photo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/perfil (1).png"))); // NOI18N
        btn_photo.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        btn_photo.setInheritsPopupMenu(true);
        btn_photo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_photoActionPerformed(evt);
            }
        });
        Cabecera.add(btn_photo, new org.netbeans.lib.awtextra.AbsoluteConstraints(600, 28, 64, 64));

        btn_LoginOut.setFont(new java.awt.Font("Tahoma", 1, 13)); // NOI18N
        btn_LoginOut.setText("Salir");
        btn_LoginOut.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_LoginOutActionPerformed(evt);
            }
        });
        Cabecera.add(btn_LoginOut, new org.netbeans.lib.awtextra.AbsoluteConstraints(900, 42, 85, 36));

        jLabel64.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        jLabel64.setForeground(new java.awt.Color(225, 230, 255));
        Cabecera.add(jLabel64, new org.netbeans.lib.awtextra.AbsoluteConstraints(678, 60, 210, 22));

        jLabel65.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jLabel65.setForeground(new java.awt.Color(255, 255, 255));
        jLabel65.setText("TIENDA GAMER");
        Cabecera.add(jLabel65, new org.netbeans.lib.awtextra.AbsoluteConstraints(90, 40, 280, 40));

        jLabel63.setFont(new java.awt.Font("Tahoma", 1, 16)); // NOI18N
        jLabel63.setForeground(new java.awt.Color(255, 255, 255));
        Cabecera.add(jLabel63, new org.netbeans.lib.awtextra.AbsoluteConstraints(678, 32, 210, 26));

        jLabel67.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel67.setForeground(new java.awt.Color(255, 255, 255));
        Cabecera.add(jLabel67, new org.netbeans.lib.awtextra.AbsoluteConstraints(678, 60, 0, 0));

        getContentPane().add(Cabecera, new org.netbeans.lib.awtextra.AbsoluteConstraints(200, 0, 1010, 120));

        jPanel5.setBackground(new java.awt.Color(255, 255, 255));
        jPanel5.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel4.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Nueva Compra", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel10.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel10.setText("Codigo del Producto:");

        jLabel11.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel11.setText("Nombre del Producto:");

        jLabel12.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel12.setText("Cantidad:");

        jLabel13.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel13.setText("Proveedor:");

        jLabel14.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel14.setText("Precio de Compra:");

        jLabel15.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel15.setText("Subtotal:");

        jLabel16.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel16.setText("ID:");

        jLabel17.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel17.setText("Total a Pagar:");

        txt_purchase_subtotal.setEditable(false);

        txt_purchase_id.setEditable(false);
        txt_purchase_id.setEnabled(false);
        txt_purchase_id.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_purchase_idActionPerformed(evt);
            }
        });

        txt_purchase_total_to_pay.setEditable(false);

        btn_add_product_to_buy.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_add_product_to_buy.setText("Agregar");

        btn_confirm_purchase.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_confirm_purchase.setText("Comprar");
        btn_confirm_purchase.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_confirm_purchaseActionPerformed(evt);
            }
        });

        btn_remove_purchase.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_remove_purchase.setText("Eliminar");

        btn_new_purchase.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_new_purchase.setText("Nuevo");

        javax.swing.GroupLayout jPanel4Layout = new javax.swing.GroupLayout(jPanel4);
        jPanel4.setLayout(jPanel4Layout);
        jPanel4Layout.setHorizontalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(jLabel11)
                        .addComponent(jLabel12, javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(jLabel13, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.PREFERRED_SIZE, 136, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jLabel10, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 147, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(txt_purchase_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_purchase_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_purchase_amount, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(cmb_purchase_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(55, 55, 55)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel14, javax.swing.GroupLayout.PREFERRED_SIZE, 153, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                        .addComponent(jLabel16, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jLabel15, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 140, Short.MAX_VALUE))
                    .addComponent(jLabel17, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(15, 15, 15)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txt_purchase_subtotal, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_purchase_price, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_purchase_id, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_purchase_total_to_pay, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(45, 45, 45)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(btn_new_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_remove_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_add_product_to_buy, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_confirm_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );
        jPanel4Layout.setVerticalGroup(
            jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel4Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel10)
                    .addComponent(txt_purchase_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel14)
                    .addComponent(txt_purchase_price, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_add_product_to_buy, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(40, 40, 40)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel11)
                    .addComponent(txt_purchase_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel15)
                    .addComponent(txt_purchase_subtotal, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_confirm_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(40, 40, 40)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel12)
                    .addComponent(txt_purchase_amount, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel16)
                    .addComponent(txt_purchase_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_remove_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(40, 40, 40)
                .addGroup(jPanel4Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel13)
                    .addComponent(cmb_purchase_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel17)
                    .addComponent(txt_purchase_total_to_pay, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_new_purchase, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(77, 77, 77))
        );

        jPanel5.add(jPanel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 310));

        purchases_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Nombre del Producto", "Cantidad", "Precio", "Subtotal", "Proveedor"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, true, true
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane1.setViewportView(purchases_table);

        jPanel5.add(jScrollPane1, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 350, 920, 120));

        jTabbedPane1.addTab("Compras", jPanel5);

        jPanel16.setBackground(new java.awt.Color(255, 255, 255));
        jPanel16.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel17.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Nueva Venta", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N
        jPanel17.setVerifyInputWhenFocusTarget(false);

        jLabel52.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel52.setText("Codigo del Producto:");

        jLabel53.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel53.setText("Nombre del Producto:");

        jLabel54.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel54.setText("Cantidad:");

        jLabel55.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel55.setText("Cedula del Cliente:");

        jLabel56.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel56.setText("Total a Pagar:");

        jLabel57.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel57.setText("ID:");

        jLabel58.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel58.setText("Precio:");

        jLabel59.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel59.setText("SubTotal:");

        jLabel60.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel60.setText("Stock:");

        jLabel61.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel61.setText("Nombre del Cliente:");

        txt_sale_product_code.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_sale_product_code.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_sale_product_codeActionPerformed(evt);
            }
        });

        txt_sale_product_name.setEditable(false);
        txt_sale_product_name.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_quantity.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_customer_id.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_total_to_pay.setEditable(false);
        txt_sale_total_to_pay.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_sale_total_to_pay.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_sale_total_to_payActionPerformed(evt);
            }
        });

        txt_sale_product_id.setEditable(false);
        txt_sale_product_id.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_price.setEditable(false);
        txt_sale_price.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_sale_price.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_sale_priceActionPerformed(evt);
            }
        });

        txt_sale_subtotal.setEditable(false);
        txt_sale_subtotal.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_stock.setEditable(false);
        txt_sale_stock.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_sale_customer_name.setEditable(false);
        txt_sale_customer_name.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        btn_add_product_sale.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_add_product_sale.setText("Agregar");

        btn_confirm_sale.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_confirm_sale.setText("Vender");
        btn_confirm_sale.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_confirm_saleActionPerformed(evt);
            }
        });

        btn_remove_sale.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_remove_sale.setText("Eliminar");

        btn_new_sale.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_new_sale.setText("Nuevo");
        btn_new_sale.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_new_saleActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel17Layout = new javax.swing.GroupLayout(jPanel17);
        jPanel17.setLayout(jPanel17Layout);
        jPanel17Layout.setHorizontalGroup(
            jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel17Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(jLabel55, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel54, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel52, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel53, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 159, Short.MAX_VALUE)
                    .addComponent(jLabel56, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(15, 15, 15)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(txt_sale_customer_id, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_sale_quantity, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_sale_total_to_pay, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(txt_sale_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_sale_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(30, 30, 30)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel60, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel59, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel58, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel57, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel61, javax.swing.GroupLayout.PREFERRED_SIZE, 154, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txt_sale_customer_name, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_subtotal, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_stock, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_price, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_product_id, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btn_add_product_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_confirm_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_remove_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_new_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(42, 42, 42))
        );
        jPanel17Layout.setVerticalGroup(
            jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel17Layout.createSequentialGroup()
                .addGap(30, 30, 30)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel52)
                    .addComponent(txt_sale_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_product_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_add_product_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel57))
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel53)
                    .addComponent(txt_sale_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_price, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_confirm_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel58))
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel54)
                    .addComponent(txt_sale_quantity, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_subtotal, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_remove_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel59))
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel55)
                    .addComponent(txt_sale_customer_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_stock, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_new_sale, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel60))
                .addGap(20, 20, 20)
                .addGroup(jPanel17Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel56)
                    .addComponent(txt_sale_total_to_pay, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_sale_customer_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel61))
                .addGap(20, 20, 20))
        );

        jPanel16.add(jPanel17, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 315));

        sales_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID Producto", "Nombre", "Cantidad", "Precio de Venta", "SubTotal", "Nombre del Cliente"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, true, true
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane10.setViewportView(sales_table);

        jPanel16.add(jScrollPane10, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 360, 910, 140));

        jTabbedPane1.addTab("Ventas", jPanel16);

        jPanel6.setBackground(new java.awt.Color(255, 255, 255));
        jPanel6.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel10.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Clientes", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel18.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel18.setText("Identificacion:");

        jLabel19.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel19.setText("Nombre Completo:");

        jLabel20.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel20.setText("Direccion:");

        jLabel21.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel21.setText("Telefono:");

        jLabel22.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel22.setText("Correo:");

        txt_customer_id.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_customer_id.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_customer_idActionPerformed(evt);
            }
        });

        txt_customer_fullname.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N

        txt_customer_address.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_customer_address.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_customer_addressActionPerformed(evt);
            }
        });

        txt_customer_telephone.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_customer_telephone.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_customer_telephoneActionPerformed(evt);
            }
        });

        txt_customer_email.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_customer_email.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_customer_emailActionPerformed(evt);
            }
        });

        btn_register_customer.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_register_customer.setText("Registrar");
        btn_register_customer.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_register_customerActionPerformed(evt);
            }
        });

        btn_update_customer.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_update_customer.setText("Modificar");

        btn_delete_customer.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_delete_customer.setText("Eliminar");

        btn_cancel_customer.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_cancel_customer.setText("Cancelar");

        javax.swing.GroupLayout jPanel10Layout = new javax.swing.GroupLayout(jPanel10);
        jPanel10.setLayout(jPanel10Layout);
        jPanel10Layout.setHorizontalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel10Layout.createSequentialGroup()
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btn_cancel_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addGap(20, 20, 20)
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addComponent(jLabel18, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(txt_customer_id, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addGap(0, 0, Short.MAX_VALUE)
                                .addComponent(jLabel20, javax.swing.GroupLayout.PREFERRED_SIZE, 74, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(72, 72, 72)
                                .addComponent(txt_customer_address, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addComponent(jLabel19, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(txt_customer_fullname, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(55, 55, 55)
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(jLabel22, javax.swing.GroupLayout.PREFERRED_SIZE, 73, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel21, javax.swing.GroupLayout.PREFERRED_SIZE, 73, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(17, 17, 17)
                                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(jPanel10Layout.createSequentialGroup()
                                        .addComponent(txt_customer_email, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(55, 55, 55)
                                        .addComponent(btn_update_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(jPanel10Layout.createSequentialGroup()
                                        .addComponent(txt_customer_telephone, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(55, 55, 55)
                                        .addComponent(btn_register_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(2, 2, 2))))
                            .addComponent(btn_delete_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(255, 255, 255))
        );
        jPanel10Layout.setVerticalGroup(
            jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel10Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel18)
                    .addComponent(jLabel21)
                    .addComponent(txt_customer_id, javax.swing.GroupLayout.DEFAULT_SIZE, 31, Short.MAX_VALUE)
                    .addComponent(txt_customer_telephone, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addGap(31, 31, 31)
                                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel19)
                                    .addComponent(jLabel22)
                                    .addComponent(txt_customer_fullname, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGroup(jPanel10Layout.createSequentialGroup()
                                .addGap(30, 30, 30)
                                .addComponent(btn_update_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel10Layout.createSequentialGroup()
                        .addGap(35, 40, Short.MAX_VALUE)
                        .addComponent(txt_customer_email, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addGap(30, 30, 30)
                        .addGroup(jPanel10Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel20)
                            .addComponent(txt_customer_address, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addContainerGap(76, Short.MAX_VALUE))
                    .addGroup(jPanel10Layout.createSequentialGroup()
                        .addGap(20, 20, 20)
                        .addComponent(btn_delete_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 31, Short.MAX_VALUE)
                        .addComponent(btn_cancel_customer, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(21, 21, 21))))
        );

        jPanel6.add(jPanel10, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 282));

        jLabel23.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel23.setText("Buscar");
        jPanel6.add(jLabel23, new org.netbeans.lib.awtextra.AbsoluteConstraints(70, 320, -1, -1));

        txt_search_customers.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        jPanel6.add(txt_search_customers, new org.netbeans.lib.awtextra.AbsoluteConstraints(130, 310, 160, 30));

        custormers_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Identificacion", "Nombre", "Telefono", "Direccion", "Correo"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane4.setViewportView(custormers_table);

        jPanel6.add(jScrollPane4, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 350, 910, 150));

        jTabbedPane1.addTab("Clientes", jPanel6);

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));
        jPanel1.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel7.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Empleados", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N
        jPanel7.setVerifyInputWhenFocusTarget(false);

        jLabel24.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel24.setText("Identificacion: ");

        jLabel25.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel25.setText("Nombre Completo:");

        jLabel26.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel26.setText("Nombre de Usuario:");

        jLabel27.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel27.setText("Rol:");

        jLabel28.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel28.setText("Direccion:");

        jLabel29.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel29.setText("Telefono:");

        jLabel30.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel30.setText("Correo:");

        jLabel31.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel31.setText("Sueldo:");

        txt_employee_id.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N

        txt_employee_fullname.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N

        txt_employee_username.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_employee_username.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_employee_usernameActionPerformed(evt);
            }
        });

        cmb_rol.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        cmb_rol.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Administrador", "Jefe de Compras", "Almacenista", "Vendedor" }));
        cmb_rol.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmb_rolActionPerformed(evt);
            }
        });

        txt_employee_address.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N

        txt_employee_telephone.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_employee_telephone.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_employee_telephoneActionPerformed(evt);
            }
        });

        txt_employee_email.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_employee_email.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_employee_emailActionPerformed(evt);
            }
        });

        txt_employee_password.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N

        btn_register_employee.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_register_employee.setText("Registrar");
        btn_register_employee.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_register_employeeActionPerformed(evt);
            }
        });

        btn_update_employee.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_update_employee.setText("Modificar");

        btn_delete_employee.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_delete_employee.setText("Eliminar");

        btn_cancel_employee.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_cancel_employee.setText("Cancelar");
        btn_cancel_employee.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_cancel_employeeActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel7Layout = new javax.swing.GroupLayout(jPanel7);
        jPanel7.setLayout(jPanel7Layout);
        jPanel7Layout.setHorizontalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel26, javax.swing.GroupLayout.PREFERRED_SIZE, 159, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel25, javax.swing.GroupLayout.PREFERRED_SIZE, 159, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel24, javax.swing.GroupLayout.PREFERRED_SIZE, 159, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel27, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(txt_employee_username, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_employee_fullname, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(txt_employee_id, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(cmb_rol, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(55, 55, 55)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel31, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel28, javax.swing.GroupLayout.DEFAULT_SIZE, 80, Short.MAX_VALUE)
                    .addComponent(jLabel30, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel29, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(15, 15, 15)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel7Layout.createSequentialGroup()
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(txt_employee_address, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txt_employee_telephone, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txt_employee_email, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(77, 77, 77)
                        .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addComponent(btn_register_employee)
                            .addComponent(btn_update_employee)
                            .addGroup(jPanel7Layout.createSequentialGroup()
                                .addGap(4, 4, 4)
                                .addComponent(btn_delete_employee, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                    .addGroup(jPanel7Layout.createSequentialGroup()
                        .addComponent(txt_employee_password, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btn_cancel_employee, javax.swing.GroupLayout.PREFERRED_SIZE, 89, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(66, 66, 66))
        );
        jPanel7Layout.setVerticalGroup(
            jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel7Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel24)
                    .addComponent(jLabel28)
                    .addComponent(txt_employee_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_employee_address, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_employee))
                .addGap(30, 30, 30)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel25)
                    .addComponent(jLabel29)
                    .addComponent(txt_employee_fullname, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_employee_telephone, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_update_employee))
                .addGap(30, 30, 30)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel26)
                    .addComponent(jLabel30)
                    .addComponent(txt_employee_username, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_employee_email, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_delete_employee))
                .addGap(30, 30, 30)
                .addGroup(jPanel7Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel27)
                    .addComponent(jLabel31)
                    .addComponent(cmb_rol, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_employee_password, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_cancel_employee))
                .addContainerGap(27, Short.MAX_VALUE))
        );

        jPanel1.add(jPanel7, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 280));

        jLabel32.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel32.setText("Buscar:");
        jPanel1.add(jLabel32, new org.netbeans.lib.awtextra.AbsoluteConstraints(60, 317, -1, 20));
        jPanel1.add(txt_search_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(130, 310, 160, 30));

        employees_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Identificacion", "Nombre", "Usuario", "Direccion", "Telefono", "Correo", "Rol", "Sueldo"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane5.setViewportView(employees_table);

        jPanel1.add(jScrollPane5, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 360, 910, 120));

        jTabbedPane1.addTab("Empleados", jPanel1);

        jPanel2.setBackground(new java.awt.Color(255, 255, 255));
        jPanel2.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel8.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Proveedores", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel33.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel33.setText("Nombre:");

        jLabel34.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel34.setText("Direccion:");

        jLabel35.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel35.setText("Telefono:");

        jLabel36.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel36.setText("Correo:");

        jLabel37.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel37.setText("Descripcion:");

        jLabel38.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel38.setText("Ciudad:");

        jLabel39.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel39.setText("ID:");

        txt_supplier_name.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_supplier_name.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_supplier_nameActionPerformed(evt);
            }
        });

        txt_supplier_addres.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_supplier_telephone.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_supplier_email.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_supplier_email.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_supplier_emailActionPerformed(evt);
            }
        });

        txt_supplier_description.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_supplier_description.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_supplier_descriptionActionPerformed(evt);
            }
        });

        cmb_supplier_city.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        cmb_supplier_city.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Cali", "Pereira", "Medellin", "Bogota" }));

        txt_supplier_id.setEditable(false);
        txt_supplier_id.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_supplier_id.setEnabled(false);
        txt_supplier_id.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_supplier_idActionPerformed(evt);
            }
        });

        btn_register_supplier.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_register_supplier.setText("Registrar");
        btn_register_supplier.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_register_supplierActionPerformed(evt);
            }
        });

        btn_update_supplier.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_update_supplier.setText("Modificar");

        btn_delete_supplier.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_delete_supplier.setText("Eliminar");

        btn_cancel_supplier.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_cancel_supplier.setText("Cancelar");

        javax.swing.GroupLayout jPanel8Layout = new javax.swing.GroupLayout(jPanel8);
        jPanel8.setLayout(jPanel8Layout);
        jPanel8Layout.setHorizontalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(44, 44, 44)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(jPanel8Layout.createSequentialGroup()
                            .addComponent(jLabel34, javax.swing.GroupLayout.PREFERRED_SIZE, 67, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGap(15, 15, 15))
                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel8Layout.createSequentialGroup()
                            .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(jLabel35, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jLabel36, javax.swing.GroupLayout.PREFERRED_SIZE, 66, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGap(15, 15, 15)
                            .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                .addComponent(txt_supplier_email, javax.swing.GroupLayout.DEFAULT_SIZE, 164, Short.MAX_VALUE)
                                .addComponent(txt_supplier_telephone))
                            .addGap(70, 70, 70)))
                    .addGroup(jPanel8Layout.createSequentialGroup()
                        .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(txt_supplier_addres, javax.swing.GroupLayout.PREFERRED_SIZE, 166, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel8Layout.createSequentialGroup()
                                .addComponent(jLabel33, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(15, 15, 15)
                                .addComponent(txt_supplier_name, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(70, 70, 70)))
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(jLabel37, javax.swing.GroupLayout.DEFAULT_SIZE, 91, Short.MAX_VALUE)
                    .addComponent(jLabel38, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel39, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(38, 38, 38)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(cmb_supplier_city, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_supplier_description, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_supplier_id, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(70, 70, 70)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btn_cancel_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_update_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_delete_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(143, 143, 143))
        );
        jPanel8Layout.setVerticalGroup(
            jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel8Layout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel33)
                    .addComponent(jLabel37)
                    .addComponent(txt_supplier_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_supplier_description, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(30, 30, 30)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel34)
                    .addComponent(txt_supplier_addres, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel38)
                    .addComponent(cmb_supplier_city, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_update_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 33, Short.MAX_VALUE)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel35)
                    .addComponent(txt_supplier_telephone, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel39)
                    .addComponent(txt_supplier_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_delete_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(28, 28, 28)
                .addGroup(jPanel8Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel36)
                    .addComponent(txt_supplier_email, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_cancel_supplier, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18))
        );

        jPanel2.add(jPanel8, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 270));

        jLabel40.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel40.setText("Buscar:");
        jPanel2.add(jLabel40, new org.netbeans.lib.awtextra.AbsoluteConstraints(80, 320, -1, -1));

        txt_search_supplier.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_search_supplierActionPerformed(evt);
            }
        });
        jPanel2.add(txt_search_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(140, 310, 160, 30));

        suppliers_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Nombre", "Descripcion", "Direccion", "Telefono", "Correo", "Ciudad"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane6.setViewportView(suppliers_table);

        jPanel2.add(jScrollPane6, new org.netbeans.lib.awtextra.AbsoluteConstraints(40, 360, 910, 130));

        jTabbedPane1.addTab("Proveedores", jPanel2);

        jPanel11.setBackground(new java.awt.Color(255, 255, 255));
        jPanel11.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel12.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Categoria", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel41.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel41.setText("ID:");

        jLabel42.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel42.setText("Nombre:");

        txt_category_id.setEditable(false);
        txt_category_id.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_category_id.setEnabled(false);
        txt_category_id.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_category_idActionPerformed(evt);
            }
        });

        txt_category_name.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        btn_register_category.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_register_category.setText("Registrar");

        btn_update_category.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_update_category.setText("Modificar");
        btn_update_category.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_update_categoryActionPerformed(evt);
            }
        });

        btn_delete_category.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_delete_category.setText("Eliminar");
        btn_delete_category.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_delete_categoryActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel12Layout = new javax.swing.GroupLayout(jPanel12);
        jPanel12.setLayout(jPanel12Layout);
        jPanel12Layout.setHorizontalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel12Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jPanel12Layout.createSequentialGroup()
                        .addComponent(jLabel41, javax.swing.GroupLayout.PREFERRED_SIZE, 68, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(12, 12, 12)
                        .addComponent(txt_category_id, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel12Layout.createSequentialGroup()
                        .addComponent(jLabel42, javax.swing.GroupLayout.PREFERRED_SIZE, 68, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(txt_category_name, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 92, Short.MAX_VALUE)
                .addGroup(jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btn_delete_category, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_category, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_update_category, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(48, 48, 48))
        );
        jPanel12Layout.setVerticalGroup(
            jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel12Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel41)
                    .addComponent(txt_category_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_category, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel12Layout.createSequentialGroup()
                        .addGap(30, 30, 30)
                        .addGroup(jPanel12Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel42)
                            .addComponent(txt_category_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jPanel12Layout.createSequentialGroup()
                        .addGap(39, 39, 39)
                        .addComponent(btn_update_category, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(30, 30, 30)
                .addComponent(btn_delete_category, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(69, Short.MAX_VALUE))
        );

        jPanel11.add(jPanel12, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 520, 270));

        jLabel43.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel43.setText("Buscar:");
        jPanel11.add(jLabel43, new org.netbeans.lib.awtextra.AbsoluteConstraints(590, 30, -1, -1));

        txt_search_category.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jPanel11.add(txt_search_category, new org.netbeans.lib.awtextra.AbsoluteConstraints(660, 20, 290, 30));

        categories_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Nombre"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane7.setViewportView(categories_table);

        jPanel11.add(jScrollPane7, new org.netbeans.lib.awtextra.AbsoluteConstraints(580, 60, 370, 220));

        jTabbedPane1.addTab("Categorias", jPanel11);

        jPanel13.setBackground(new java.awt.Color(255, 255, 255));
        jPanel13.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jLabel44.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jLabel44.setText("Compras Realizadas");
        jPanel13.add(jLabel44, new org.netbeans.lib.awtextra.AbsoluteConstraints(390, 250, -1, -1));

        table_all_purchases.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Factura", "Compra", "Total de Compra", "Fecha de Compra"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane8.setViewportView(table_all_purchases);

        jPanel13.add(jScrollPane8, new org.netbeans.lib.awtextra.AbsoluteConstraints(30, 300, 920, 170));

        jLabel62.setFont(new java.awt.Font("Tahoma", 1, 24)); // NOI18N
        jLabel62.setText("Ventas Realizadas");
        jPanel13.add(jLabel62, new org.netbeans.lib.awtextra.AbsoluteConstraints(390, 20, -1, -1));

        table_all_sales.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Factura Venta", "Cliente", "Empleado", "Total", "Fecha de Venta"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane9.setViewportView(table_all_sales);

        jPanel13.add(jScrollPane9, new org.netbeans.lib.awtextra.AbsoluteConstraints(30, 70, 920, 160));

        jTabbedPane1.addTab("Reportes", jPanel13);

        jPanel14.setBackground(new java.awt.Color(255, 255, 255));
        jPanel14.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel15.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Editar Perfil", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel45.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel45.setText("Identificacion:");

        jLabel46.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel46.setText("Nombre:");

        jLabel47.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel47.setText("Direccion:");

        jLabel48.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel48.setText("Telefono:");

        jLabel49.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel49.setText("Correo:");

        jLabel50.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel50.setText("Nueva Contraseña");

        jLabel51.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel51.setText("Confirmar Contraseña");

        txt_id_profile.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_id_profile.setEnabled(false);
        txt_id_profile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_id_profileActionPerformed(evt);
            }
        });

        txt_name_profile.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_name_profile.setEnabled(false);

        txt_address_profile.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_address_profile.setEnabled(false);
        txt_address_profile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_address_profileActionPerformed(evt);
            }
        });

        txt_phone_profile.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_phone_profile.setEnabled(false);
        txt_phone_profile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_phone_profileActionPerformed(evt);
            }
        });

        txt_email_profile.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        txt_email_profile.setEnabled(false);
        txt_email_profile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_email_profileActionPerformed(evt);
            }
        });

        txt_password_modify.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        txt_password_modify_confirm.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N

        btn_modify_data.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_modify_data.setText("Modificar");
        btn_modify_data.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_modify_dataActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel15Layout = new javax.swing.GroupLayout(jPanel15);
        jPanel15.setLayout(jPanel15Layout);
        jPanel15Layout.setHorizontalGroup(
            jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel15Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(jLabel46, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel47, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel48, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel49, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel45, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(15, 15, 15)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel15Layout.createSequentialGroup()
                        .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txt_name_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txt_id_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(60, 60, 60)
                        .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel50)
                            .addComponent(jLabel51))
                        .addGap(15, 15, 15)
                        .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txt_password_modify_confirm, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(jPanel15Layout.createSequentialGroup()
                                .addComponent(txt_password_modify, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 64, Short.MAX_VALUE)
                                .addComponent(btn_modify_data, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addComponent(txt_address_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_phone_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_email_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(50, 50, 50))
        );
        jPanel15Layout.setVerticalGroup(
            jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel15Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jLabel45)
                        .addComponent(jLabel50)
                        .addComponent(txt_password_modify, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(btn_modify_data, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel15Layout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(txt_id_profile, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(30, 30, 30)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel46)
                    .addComponent(txt_name_profile, javax.swing.GroupLayout.DEFAULT_SIZE, 30, Short.MAX_VALUE)
                    .addComponent(jLabel51)
                    .addComponent(txt_password_modify_confirm, javax.swing.GroupLayout.DEFAULT_SIZE, 30, Short.MAX_VALUE))
                .addGap(30, 30, 30)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel47)
                    .addComponent(txt_address_profile, javax.swing.GroupLayout.DEFAULT_SIZE, 30, Short.MAX_VALUE))
                .addGap(30, 30, 30)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel48)
                    .addComponent(txt_phone_profile, javax.swing.GroupLayout.DEFAULT_SIZE, 30, Short.MAX_VALUE))
                .addGap(30, 30, 30)
                .addGroup(jPanel15Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel49)
                    .addComponent(txt_email_profile, javax.swing.GroupLayout.DEFAULT_SIZE, 30, Short.MAX_VALUE))
                .addGap(30, 30, 30))
        );

        jPanel14.add(jPanel15, new org.netbeans.lib.awtextra.AbsoluteConstraints(35, 20, 920, 390));

        jTabbedPane1.addTab("Perfil", jPanel14);

        jPanel3.setBackground(new java.awt.Color(255, 255, 255));
        jPanel3.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel9.setBorder(javax.swing.BorderFactory.createTitledBorder(null, "Productos", javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 12))); // NOI18N

        jLabel3.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel3.setText("Codigo:");

        jLabel4.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel4.setText("Nombre:");

        jLabel5.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel5.setText("Precio de Venta:");

        jLabel6.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel6.setText("Descripcion:");

        jLabel7.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel7.setText("Categoria:");

        jLabel8.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel8.setText("ID:");

        txt_product_code.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_product_code.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_product_codeActionPerformed(evt);
            }
        });

        txt_product_name.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_product_name.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_product_nameActionPerformed(evt);
            }
        });

        txt_product_unit_price.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_product_unit_price.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_product_unit_priceActionPerformed(evt);
            }
        });

        txt_product_description.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        txt_product_id.setEditable(false);
        txt_product_id.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N
        txt_product_id.setEnabled(false);
        txt_product_id.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_product_idActionPerformed(evt);
            }
        });

        cmd_categories.setFont(new java.awt.Font("Tahoma", 0, 14)); // NOI18N

        btn_register_product.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_register_product.setText("Registrar");
        btn_register_product.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_register_productActionPerformed(evt);
            }
        });

        btn_update_product.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_update_product.setText("Modificar");

        btn_delete_product.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_delete_product.setText("Desactivar");

        btn_cancel_product.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_cancel_product.setText("Cancelar");

        btn_activate_product.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        btn_activate_product.setText("Activar Producto");
        btn_activate_product.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btn_activate_productActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel9Layout = new javax.swing.GroupLayout(jPanel9);
        jPanel9.setLayout(jPanel9Layout);
        jPanel9Layout.setHorizontalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGap(52, 52, 52)
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addComponent(jLabel3)
                                .addGap(15, 15, 15))
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addComponent(jLabel4)
                                .addGap(18, 18, 18)))
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addComponent(txt_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(55, 55, 55)
                                .addComponent(jLabel6))
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addComponent(txt_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(52, 52, 52)
                                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel8)
                                    .addComponent(jLabel7)))))
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jPanel9Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 113, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(15, 15, 15)
                        .addComponent(txt_product_unit_price, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(15, 15, 15)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txt_product_description, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(cmd_categories, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_product_id, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGap(60, 60, 60)
                        .addComponent(btn_register_product, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 20, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel9Layout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btn_update_product, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)))
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btn_cancel_product, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_delete_product, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(26, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel9Layout.createSequentialGroup()
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(btn_activate_product, javax.swing.GroupLayout.PREFERRED_SIZE, 158, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(60, 60, 60))
        );
        jPanel9Layout.setVerticalGroup(
            jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel9Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel3)
                    .addComponent(jLabel6)
                    .addComponent(txt_product_code, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txt_product_description, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_register_product, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btn_delete_product, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel9Layout.createSequentialGroup()
                        .addGap(30, 30, 30)
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jLabel7)
                                .addComponent(cmd_categories, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel9Layout.createSequentialGroup()
                                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(txt_product_name, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel4))
                                .addGap(30, 30, 30)
                                .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jLabel5)
                                    .addComponent(txt_product_unit_price, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel8)
                                    .addComponent(txt_product_id, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addGap(2, 2, 2))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel9Layout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel9Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btn_cancel_product, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(btn_update_product, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(37, 37, 37)))
                .addComponent(btn_activate_product, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(36, Short.MAX_VALUE))
        );

        jPanel3.add(jPanel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 20, 940, 260));

        products_table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Id", "Codigo", "Nombre", "Descripcion", "Precio de venta", "Cantidad", "Categoria", "status"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, true
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane2.setViewportView(products_table);

        jPanel3.add(jScrollPane2, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 330, 950, 110));

        jLabel9.setFont(new java.awt.Font("Tahoma", 1, 14)); // NOI18N
        jLabel9.setText("Buscar:");
        jPanel3.add(jLabel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(100, 300, -1, -1));

        txt_search_product.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        txt_search_product.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txt_search_productActionPerformed(evt);
            }
        });
        jPanel3.add(txt_search_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 290, 160, 30));

        jTabbedPane1.addTab("Productos", jPanel3);

        getContentPane().add(jTabbedPane1, new org.netbeans.lib.awtextra.AbsoluteConstraints(200, 80, 1010, 600));

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btn_photoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_photoActionPerformed
        if (loggedEmployee != null) {
            javax.swing.ImageIcon updated = AvatarHelper.chooseAndSaveEmployeePhoto(
                    this, loggedEmployee.getId(), loggedEmployee.getFull_name(), 64);
            if (updated != null) {
                btn_photo.setIcon(updated);
            }
        }
    }//GEN-LAST:event_btn_photoActionPerformed

    /**
     * Configura la presentación visual moderna de la cabecera:
     * avatar circular del empleado, tipografía del nombre y rol, y botón de salida estilizado.
     */
    
    /**
     * Configura el panel lateral de visualizacion y subida de fotos para productos.
     */
        /**
     * Aplica estilo moderno, bordes redondeados, cursor de mano y paleta gamer
     * a un boton de accion.
     */
    public static void applyButtonStyle(javax.swing.JButton btn, String type) {
        if (btn == null) return;
        btn.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
        btn.setFocusPainted(false);
        btn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btn.putClientProperty("JButton.buttonType", "roundRect");
        btn.putClientProperty("JComponent.roundRect", true);

        switch (type) {
            case "PRIMARY":
                btn.setBackground(new java.awt.Color(79, 70, 229));
                btn.setForeground(java.awt.Color.WHITE);
                break;
            case "EDIT":
                btn.setBackground(new java.awt.Color(2, 132, 199));
                btn.setForeground(java.awt.Color.WHITE);
                break;
            case "DANGER":
                btn.setBackground(new java.awt.Color(225, 29, 72));
                btn.setForeground(java.awt.Color.WHITE);
                break;
            case "NEUTRAL":
                btn.setBackground(new java.awt.Color(100, 116, 139));
                btn.setForeground(java.awt.Color.WHITE);
                break;
            case "SUCCESS":
                btn.setBackground(new java.awt.Color(16, 185, 129));
                btn.setForeground(java.awt.Color.WHITE);
                break;
            case "PURPLE":
                btn.setBackground(new java.awt.Color(124, 58, 237));
                btn.setForeground(java.awt.Color.WHITE);
                break;
        }
    }

    /**
     * Estandariza la alineacion, tamano uniforme (155x34) y estetica moderna
     * de todos los paneles y botones en cada pestana del sistema.
     */
        /**
     * Estandariza la alineacion, tamano uniforme (155x34) y estetica moderna
     * de todos los paneles y botones en cada pestana del sistema.
     */
    private void setupModernButtonsAndLayouts() {
        // --- 1. APLICAR ESTILO VISUAL A TODOS LOS BOTONES ---
        applyButtonStyle(btn_register_product, "PRIMARY");
        applyButtonStyle(btn_update_product, "EDIT");
        applyButtonStyle(btn_delete_product, "DANGER");
        applyButtonStyle(btn_cancel_product, "NEUTRAL");
        applyButtonStyle(btn_activate_product, "SUCCESS");
        applyButtonStyle(btn_upload_product_photo, "PURPLE");
        applyButtonStyle(btn_remove_product_photo, "NEUTRAL");

        applyButtonStyle(btn_add_product_to_buy, "PRIMARY");
        applyButtonStyle(btn_confirm_purchase, "SUCCESS");
        applyButtonStyle(btn_remove_purchase, "DANGER");
        applyButtonStyle(btn_new_purchase, "NEUTRAL");

        applyButtonStyle(btn_add_product_sale, "PRIMARY");
        applyButtonStyle(btn_confirm_sale, "SUCCESS");
        applyButtonStyle(btn_remove_sale, "DANGER");
        applyButtonStyle(btn_new_sale, "NEUTRAL");

        applyButtonStyle(btn_register_customer, "PRIMARY");
        applyButtonStyle(btn_update_customer, "EDIT");
        applyButtonStyle(btn_delete_customer, "DANGER");
        applyButtonStyle(btn_cancel_customer, "NEUTRAL");

        applyButtonStyle(btn_register_employee, "PRIMARY");
        applyButtonStyle(btn_update_employee, "EDIT");
        applyButtonStyle(btn_delete_employee, "DANGER");
        applyButtonStyle(btn_cancel_employee, "NEUTRAL");

        applyButtonStyle(btn_register_supplier, "PRIMARY");
        applyButtonStyle(btn_update_supplier, "EDIT");
        applyButtonStyle(btn_delete_supplier, "DANGER");
        applyButtonStyle(btn_cancel_supplier, "NEUTRAL");

        applyButtonStyle(btn_register_category, "PRIMARY");
        applyButtonStyle(btn_update_category, "EDIT");
        applyButtonStyle(btn_delete_category, "DANGER");

        applyButtonStyle(btn_modify_data, "EDIT");
        applyButtonStyle(btn_refresh_kardex, "EDIT");
        applyButtonStyle(btn_ajuste_inventario, "PRIMARY");
        applyButtonStyle(btn_edit_salary, "EDIT");

        // --- 2. RECONFIGURAR COMPRAS (jPanel4) ---
        jPanel4.removeAll();
        jPanel4.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel4.add(jLabel10, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 25, 155, 30));
        jPanel4.add(txt_purchase_product_code, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 25, 145, 30));

        jPanel4.add(jLabel11, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 70, 155, 30));
        jPanel4.add(txt_purchase_product_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 70, 145, 30));

        jPanel4.add(jLabel12, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 115, 155, 30));
        jPanel4.add(txt_purchase_amount, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 115, 145, 30));

        jPanel4.add(jLabel13, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 160, 155, 30));
        jPanel4.add(cmb_purchase_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 160, 145, 30));

        jPanel4.add(jLabel14, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 25, 135, 30));
        jPanel4.add(txt_purchase_price, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 25, 150, 30));

        jPanel4.add(jLabel15, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 70, 135, 30));
        jPanel4.add(txt_purchase_subtotal, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 70, 150, 30));

        jPanel4.add(jLabel16, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 115, 135, 30));
        jPanel4.add(txt_purchase_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 115, 150, 30));

        jPanel4.add(jLabel17, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 160, 135, 30));
        jPanel4.add(txt_purchase_total_to_pay, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 160, 150, 30));

        jPanel4.add(btn_add_product_to_buy, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 25, 155, 34));
        jPanel4.add(btn_confirm_purchase, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 70, 155, 34));
        jPanel4.add(btn_remove_purchase, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 115, 155, 34));
        jPanel4.add(btn_new_purchase, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 160, 155, 34));

        if (jPanel5.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs5 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel5.getLayout();
            abs5.addLayoutComponent(jPanel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 220));
            abs5.addLayoutComponent(jScrollPane1, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 255, 960, 290));
        }

        // --- 3. RECONFIGURAR VENTAS (jPanel17) ---
        jPanel17.removeAll();
        jPanel17.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel17.add(jLabel52, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 20, 155, 30));
        jPanel17.add(txt_sale_product_code, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 20, 145, 30));

        jPanel17.add(jLabel53, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 60, 155, 30));
        jPanel17.add(txt_sale_product_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 60, 145, 30));

        jPanel17.add(jLabel54, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 100, 155, 30));
        jPanel17.add(txt_sale_quantity, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 100, 145, 30));

        jPanel17.add(jLabel55, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 140, 155, 30));
        jPanel17.add(txt_sale_customer_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 140, 145, 30));

        jPanel17.add(jLabel56, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 180, 155, 30));
        jPanel17.add(txt_sale_total_to_pay, new org.netbeans.lib.awtextra.AbsoluteConstraints(175, 180, 145, 30));

        jPanel17.add(jLabel57, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 20, 135, 30));
        jPanel17.add(txt_sale_product_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 20, 150, 30));

        jPanel17.add(jLabel58, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 60, 135, 30));
        jPanel17.add(txt_sale_price, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 60, 150, 30));

        jPanel17.add(jLabel59, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 100, 135, 30));
        jPanel17.add(txt_sale_subtotal, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 100, 150, 30));

        jPanel17.add(jLabel60, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 140, 135, 30));
        jPanel17.add(txt_sale_stock, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 140, 150, 30));

        jPanel17.add(jLabel61, new org.netbeans.lib.awtextra.AbsoluteConstraints(335, 180, 135, 30));
        jPanel17.add(txt_sale_customer_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(475, 180, 150, 30));

        jPanel17.add(btn_add_product_sale, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 25, 155, 34));
        jPanel17.add(btn_confirm_sale, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 75, 155, 34));
        jPanel17.add(btn_remove_sale, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 125, 155, 34));
        jPanel17.add(btn_new_sale, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 175, 155, 34));

        if (jPanel16.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs16 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel16.getLayout();
            abs16.addLayoutComponent(jPanel17, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 230));
            abs16.addLayoutComponent(jScrollPane10, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 260, 960, 285));
        }

        // --- 4. RECONFIGURAR CLIENTES (jPanel10) ---
        jPanel10.removeAll();
        jPanel10.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel10.add(jLabel18, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 30, 140, 30));
        jPanel10.add(txt_customer_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 30, 140, 30));

        jPanel10.add(jLabel19, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 80, 140, 30));
        jPanel10.add(txt_customer_fullname, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 80, 140, 30));

        jPanel10.add(jLabel20, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 130, 140, 30));
        jPanel10.add(txt_customer_address, new org.netbeans.lib.awtextra.AbsoluteConstraints(160, 130, 140, 30));

        jPanel10.add(jLabel21, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 30, 95, 30));
        jPanel10.add(txt_customer_telephone, new org.netbeans.lib.awtextra.AbsoluteConstraints(420, 30, 165, 30));

        jPanel10.add(jLabel22, new org.netbeans.lib.awtextra.AbsoluteConstraints(320, 80, 95, 30));
        jPanel10.add(txt_customer_email, new org.netbeans.lib.awtextra.AbsoluteConstraints(420, 80, 165, 30));

        jPanel10.add(btn_register_customer, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 20, 155, 34));
        jPanel10.add(btn_update_customer, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 65, 155, 34));
        jPanel10.add(btn_delete_customer, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 110, 155, 34));
        jPanel10.add(btn_cancel_customer, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 155, 155, 34));

        if (jPanel6.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs6 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel6.getLayout();
            abs6.addLayoutComponent(jPanel10, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 210));
            abs6.addLayoutComponent(jLabel23, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 242, -1, -1));
            abs6.addLayoutComponent(txt_search_customers, new org.netbeans.lib.awtextra.AbsoluteConstraints(90, 237, 240, 30));
            abs6.addLayoutComponent(jScrollPane4, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 280, 960, 270));
        }

        // --- 5. RECONFIGURAR EMPLEADOS (jPanel7) ---
        jPanel7.removeAll();
        jPanel7.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel7.add(jLabel24, new org.netbeans.lib.awtextra.AbsoluteConstraints(12, 25, 142, 30));
        jPanel7.add(txt_employee_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(156, 25, 138, 30));

        jPanel7.add(jLabel25, new org.netbeans.lib.awtextra.AbsoluteConstraints(12, 70, 142, 30));
        jPanel7.add(txt_employee_fullname, new org.netbeans.lib.awtextra.AbsoluteConstraints(156, 70, 138, 30));

        jPanel7.add(jLabel26, new org.netbeans.lib.awtextra.AbsoluteConstraints(12, 115, 142, 30));
        jPanel7.add(txt_employee_username, new org.netbeans.lib.awtextra.AbsoluteConstraints(156, 115, 138, 30));

        jPanel7.add(jLabel27, new org.netbeans.lib.awtextra.AbsoluteConstraints(12, 160, 142, 30));
        jPanel7.add(cmb_rol, new org.netbeans.lib.awtextra.AbsoluteConstraints(156, 160, 138, 30));

        jPanel7.add(jLabel28, new org.netbeans.lib.awtextra.AbsoluteConstraints(304, 25, 82, 30));
        jPanel7.add(txt_employee_address, new org.netbeans.lib.awtextra.AbsoluteConstraints(388, 25, 164, 30));

        jPanel7.add(jLabel29, new org.netbeans.lib.awtextra.AbsoluteConstraints(304, 70, 82, 30));
        jPanel7.add(txt_employee_telephone, new org.netbeans.lib.awtextra.AbsoluteConstraints(388, 70, 164, 30));

        jPanel7.add(jLabel30, new org.netbeans.lib.awtextra.AbsoluteConstraints(304, 115, 82, 30));
        jPanel7.add(txt_employee_email, new org.netbeans.lib.awtextra.AbsoluteConstraints(388, 115, 164, 30));

        jLabel31.setText("Sueldo:");
        jPanel7.add(jLabel31, new org.netbeans.lib.awtextra.AbsoluteConstraints(304, 160, 82, 30));
        jPanel7.add(txt_employee_salary, new org.netbeans.lib.awtextra.AbsoluteConstraints(388, 160, 164, 30));

        javax.swing.JLabel lblEmpPass = new javax.swing.JLabel("Contraseña:");
        lblEmpPass.setFont(new java.awt.Font("Tahoma", 1, 14));
        jPanel7.add(lblEmpPass, new org.netbeans.lib.awtextra.AbsoluteConstraints(564, 25, 182, 25));
        txt_employee_password.setToolTipText("Contraseña del empleado (si se deja vacía al crear, se asigna 123456)");
        jPanel7.add(txt_employee_password, new org.netbeans.lib.awtextra.AbsoluteConstraints(564, 55, 182, 30));

        javax.swing.JLabel lblEmpPassHint = new javax.swing.JLabel("<html><span style='color:#64748b;font-size:10px'>• Al crear vacío = <b>123456</b><br>• Al editar vacío = no cambia</span></html>");
        jPanel7.add(lblEmpPassHint, new org.netbeans.lib.awtextra.AbsoluteConstraints(564, 92, 188, 45));

        jPanel7.add(btn_register_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 20, 155, 34));
        jPanel7.add(btn_update_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 65, 155, 34));
        jPanel7.add(btn_delete_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 110, 155, 34));
        jPanel7.add(btn_cancel_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 155, 155, 34));

        if (jPanel1.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs1 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel1.getLayout();
            abs1.addLayoutComponent(jPanel7, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 215));
            abs1.addLayoutComponent(jLabel32, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 245, -1, -1));
            abs1.addLayoutComponent(txt_search_employee, new org.netbeans.lib.awtextra.AbsoluteConstraints(90, 240, 240, 30));
            abs1.addLayoutComponent(jScrollPane5, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 285, 960, 265));
        }

        // --- 6. RECONFIGURAR PROVEEDORES (jPanel8) ---
        jPanel8.removeAll();
        jPanel8.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel8.add(jLabel33, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 25, 95, 30));
        jPanel8.add(txt_supplier_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 25, 165, 30));

        jPanel8.add(jLabel34, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 70, 95, 30));
        jPanel8.add(txt_supplier_addres, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 70, 165, 30));

        jPanel8.add(jLabel35, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 115, 95, 30));
        jPanel8.add(txt_supplier_telephone, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 115, 165, 30));

        jPanel8.add(jLabel36, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 160, 95, 30));
        jPanel8.add(txt_supplier_email, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 160, 165, 30));

        jPanel8.add(jLabel37, new org.netbeans.lib.awtextra.AbsoluteConstraints(300, 25, 105, 30));
        jPanel8.add(txt_supplier_description, new org.netbeans.lib.awtextra.AbsoluteConstraints(410, 25, 165, 30));

        jPanel8.add(jLabel38, new org.netbeans.lib.awtextra.AbsoluteConstraints(300, 70, 105, 30));
        jPanel8.add(cmb_supplier_city, new org.netbeans.lib.awtextra.AbsoluteConstraints(410, 70, 165, 30));

        jPanel8.add(jLabel39, new org.netbeans.lib.awtextra.AbsoluteConstraints(300, 115, 105, 30));
        jPanel8.add(txt_supplier_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(410, 115, 165, 30));

        jPanel8.add(btn_register_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 20, 155, 34));
        jPanel8.add(btn_update_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 65, 155, 34));
        jPanel8.add(btn_delete_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 110, 155, 34));
        jPanel8.add(btn_cancel_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(765, 155, 155, 34));

        if (jPanel2.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs2 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel2.getLayout();
            abs2.addLayoutComponent(jPanel8, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 215));
            abs2.addLayoutComponent(jLabel40, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 245, -1, -1));
            abs2.addLayoutComponent(txt_search_supplier, new org.netbeans.lib.awtextra.AbsoluteConstraints(90, 240, 240, 30));
            abs2.addLayoutComponent(jScrollPane6, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 285, 960, 265));
        }

        // --- 7. RECONFIGURAR CATEGORIAS (jPanel12) ---
        jPanel12.removeAll();
        jPanel12.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        jPanel12.add(jLabel41, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 40, 70, 30));
        jPanel12.add(txt_category_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(100, 40, 180, 30));

        jPanel12.add(jLabel42, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 100, 70, 30));
        jPanel12.add(txt_category_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(100, 100, 180, 30));

        jPanel12.add(btn_register_category, new org.netbeans.lib.awtextra.AbsoluteConstraints(315, 35, 155, 34));
        jPanel12.add(btn_update_category, new org.netbeans.lib.awtextra.AbsoluteConstraints(315, 80, 155, 34));
        jPanel12.add(btn_delete_category, new org.netbeans.lib.awtextra.AbsoluteConstraints(315, 125, 155, 34));

        if (jPanel11.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout abs11 = (org.netbeans.lib.awtextra.AbsoluteLayout) jPanel11.getLayout();
            abs11.addLayoutComponent(jPanel12, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 500, 230));
            abs11.addLayoutComponent(jLabel43, new org.netbeans.lib.awtextra.AbsoluteConstraints(550, 20, -1, -1));
            abs11.addLayoutComponent(txt_search_category, new org.netbeans.lib.awtextra.AbsoluteConstraints(615, 15, 360, 30));
            abs11.addLayoutComponent(jScrollPane7, new org.netbeans.lib.awtextra.AbsoluteConstraints(550, 55, 430, 490));
        }

        // Refrescar
        jPanel4.revalidate(); jPanel4.repaint();
        jPanel17.revalidate(); jPanel17.repaint();
        jPanel10.revalidate(); jPanel10.repaint();
        jPanel7.revalidate(); jPanel7.repaint();
        jPanel8.revalidate(); jPanel8.repaint();
        jPanel12.revalidate(); jPanel12.repaint();
    }

    private void setupProductPhotoPanel() {
        // Reconfigurar jPanel3 a layout absoluto completo
        jPanel3.removeAll();
        jPanel3.setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());
        jPanel3.add(jPanel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 15, 960, 255));
        jPanel3.add(jLabel9, new org.netbeans.lib.awtextra.AbsoluteConstraints(25, 282, -1, -1));
        jPanel3.add(txt_search_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(90, 277, 240, 30));
        jPanel3.add(jScrollPane2, new org.netbeans.lib.awtextra.AbsoluteConstraints(20, 318, 960, 240));

        // Crear la tarjeta de la foto del producto
        pnl_product_photo = new javax.swing.JPanel();
        pnl_product_photo.setBorder(javax.swing.BorderFactory.createTitledBorder(
                null, "Foto del Producto",
                javax.swing.border.TitledBorder.CENTER,
                javax.swing.border.TitledBorder.DEFAULT_POSITION,
                new java.awt.Font("Tahoma", java.awt.Font.BOLD, 11)));
        pnl_product_photo.setLayout(new java.awt.BorderLayout(0, 4));
        pnl_product_photo.setOpaque(false);

        lbl_product_photo = new javax.swing.JLabel();
        lbl_product_photo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lbl_product_photo.setIcon(ProductImageHelper.getProductImage(null, 125, 125));
        lbl_product_photo.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        lbl_product_photo.setToolTipText("Haz clic aquí para seleccionar o cambiar la foto");

        javax.swing.JPanel pnlBtns = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 3));
        pnlBtns.setOpaque(false);

        btn_upload_product_photo = new javax.swing.JButton("Subir Foto");
        btn_upload_product_photo.setFont(new java.awt.Font("Tahoma", java.awt.Font.BOLD, 11));
        btn_upload_product_photo.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));

        btn_remove_product_photo = new javax.swing.JButton("Quitar Foto");
        btn_remove_product_photo.setFont(new java.awt.Font("Tahoma", java.awt.Font.PLAIN, 11));
        btn_remove_product_photo.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));

        pnlBtns.add(btn_upload_product_photo);
        pnlBtns.add(btn_remove_product_photo);

        pnl_product_photo.add(lbl_product_photo, java.awt.BorderLayout.CENTER);
        pnl_product_photo.add(pnlBtns, java.awt.BorderLayout.SOUTH);

        // Reconfigurar jPanel9 con un layout limpio y ordenado sin cortes
        jPanel9.removeAll();
        org.netbeans.lib.awtextra.AbsoluteLayout layout9 = new org.netbeans.lib.awtextra.AbsoluteLayout();
        jPanel9.setLayout(layout9);

        // Columna 1 (Código, Nombre, Precio Venta)
        jPanel9.add(jLabel3, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 30, 95, 30));
        jPanel9.add(txt_product_code, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 30, 150, 30));

        jPanel9.add(jLabel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 80, 95, 30));
        jPanel9.add(txt_product_name, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 80, 150, 30));

        jLabel5.setText("Precio Venta:");
        jPanel9.add(jLabel5, new org.netbeans.lib.awtextra.AbsoluteConstraints(15, 130, 95, 30));
        jPanel9.add(txt_product_unit_price, new org.netbeans.lib.awtextra.AbsoluteConstraints(115, 130, 150, 30));

        // Columna 2 (Descripción, Categoría, ID)
        jPanel9.add(jLabel6, new org.netbeans.lib.awtextra.AbsoluteConstraints(280, 30, 95, 30));
        jPanel9.add(txt_product_description, new org.netbeans.lib.awtextra.AbsoluteConstraints(380, 30, 165, 30));

        jPanel9.add(jLabel7, new org.netbeans.lib.awtextra.AbsoluteConstraints(280, 80, 95, 30));
        jPanel9.add(cmd_categories, new org.netbeans.lib.awtextra.AbsoluteConstraints(380, 80, 165, 30));

        jPanel9.add(jLabel8, new org.netbeans.lib.awtextra.AbsoluteConstraints(280, 130, 95, 30));
        jPanel9.add(txt_product_id, new org.netbeans.lib.awtextra.AbsoluteConstraints(380, 130, 165, 30));

        // Columna 3: Tarjeta de Foto
        jPanel9.add(pnl_product_photo, new org.netbeans.lib.awtextra.AbsoluteConstraints(565, 20, 185, 215));

        // Columna 4: Botones CRUD (uniformes y sin recortes)
        jPanel9.add(btn_register_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(770, 25, 165, 32));
        jPanel9.add(btn_update_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(770, 67, 165, 32));
        jPanel9.add(btn_delete_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(770, 109, 165, 32));
        jPanel9.add(btn_cancel_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(770, 151, 165, 32));
        jPanel9.add(btn_activate_product, new org.netbeans.lib.awtextra.AbsoluteConstraints(770, 193, 165, 32));

        jPanel9.revalidate();
        jPanel9.repaint();
        jPanel3.revalidate();
        jPanel3.repaint();
    }

    /**
     * Aplica estilo moderno, alturas confortables (28px), renderizadores zebra con badges de estado,
     * alineaciones inteligentes y proporciones optimizadas a todas las tablas del sistema.
     */
    public void setupModernTablesStyle() {
        Models.GenericTableRenderer genericRenderer = new Models.GenericTableRenderer();
        Models.Renderers productRenderer = new Models.Renderers();

        // 1. Limpiar fondos grises de todos los viewports en scrollpanes
        javax.swing.JScrollPane[] allScrolls = {
            jScrollPane1, jScrollPane2, jScrollPane4, jScrollPane5,
            jScrollPane6, jScrollPane7, jScrollPane8, jScrollPane9, jScrollPane10
        };
        for (javax.swing.JScrollPane sp : allScrolls) {
            if (sp != null) {
                sp.getViewport().setBackground(java.awt.Color.WHITE);
                sp.setBackground(java.awt.Color.WHITE);
                sp.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(226, 232, 240)));
            }
        }

        styleTable(products_table, productRenderer, 50, 95, 175, 230, 115, 80, 125, 90);
        styleTable(purchases_table, genericRenderer, 55, 220, 80, 110, 110, 225, 120);
        styleTable(sales_table, genericRenderer, 55, 220, 80, 110, 110, 225, 120);
        styleTable(custormers_table, genericRenderer, 120, 220, 120, 240, 250);
        styleTable(employees_table, genericRenderer, 95, 175, 105, 155, 110, 175, 105, 130);
        styleTable(suppliers_table, genericRenderer, 90, 180, 110, 180, 200, 110, 90);
        styleTable(categories_table, genericRenderer, 80, 450);
        styleTable(table_all_sales, genericRenderer, 100, 210, 200, 120, 160, 130);
        styleTable(table_all_purchases, genericRenderer, 100, 260, 140, 160, 140);
        if (table_employee_salaries != null) {
            styleTable(table_employee_salaries, genericRenderer, 110, 180, 110, 100, 110, 180, 130);
        }
    }

    private void styleTable(javax.swing.JTable table, javax.swing.table.TableCellRenderer renderer, int... colWidths) {
        if (table == null) return;
        table.setRowHeight(28);
        table.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 13));
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new java.awt.Dimension(0, 0));
        table.setDefaultRenderer(Object.class, renderer);
        table.setBackground(java.awt.Color.WHITE);

        if (table.getParent() instanceof javax.swing.JViewport) {
            ((javax.swing.JViewport) table.getParent()).setBackground(java.awt.Color.WHITE);
        }

        javax.swing.table.JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
            header.setPreferredSize(new java.awt.Dimension(0, 32));
            header.setReorderingAllowed(false);
        }

        applyColumnWidths(table, colWidths);
    }

    public static void applyColumnWidths(javax.swing.JTable table, int... widths) {
        if (table == null || table.getColumnModel() == null) return;
        javax.swing.table.TableColumnModel cm = table.getColumnModel();
        for (int i = 0; i < widths.length && i < cm.getColumnCount(); i++) {
            cm.getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private void setupHeaderProfile() {
        if (loggedEmployee == null) {
            return;
        }

        // 1. Configurar avatar moderno y foto
        AvatarHelper.applyPhotoToButton(btn_photo, loggedEmployee.getId(), loggedEmployee.getFull_name(), 64);

        // 2. Nombre del empleado (destacado arriba)
        String nombre = loggedEmployee.getFull_name();
        jLabel63.setText(nombre != null && !nombre.trim().isEmpty() ? nombre : "Empleado");
        jLabel63.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 16));
        jLabel63.setForeground(java.awt.Color.WHITE);

        // 3. Rol del empleado (badge / subtítulo estilizado abajo)
        String rol = loggedEmployee.getRol();
        String rolFormateado = (rol != null && !rol.trim().isEmpty()) ? rol.toUpperCase() : "EMPLEADO";
        jLabel64.setText("●  " + rolFormateado);
        jLabel64.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
        jLabel64.setForeground(new java.awt.Color(225, 230, 255));

        // 4. Ocultar label redundante
        jLabel67.setVisible(false);

        // 5. Botón Salir moderno
        btn_LoginOut.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
        btn_LoginOut.setFocusPainted(false);
        btn_LoginOut.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btn_LoginOut.setBackground(java.awt.Color.WHITE);
        btn_LoginOut.setForeground(new java.awt.Color(220, 53, 69));
        btn_LoginOut.setBorder(new javax.swing.border.LineBorder(new java.awt.Color(255, 255, 255), 1, true));

        btn_LoginOut.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                btn_LoginOut.setBackground(new java.awt.Color(255, 235, 238));
                btn_LoginOut.setForeground(new java.awt.Color(190, 20, 40));
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent evt) {
                btn_LoginOut.setBackground(java.awt.Color.WHITE);
                btn_LoginOut.setForeground(new java.awt.Color(220, 53, 69));
            }
        });

        // Asegurar restricciones en AbsoluteLayout
        if (Cabecera.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout absLayout = (org.netbeans.lib.awtextra.AbsoluteLayout) Cabecera.getLayout();
            absLayout.addLayoutComponent(btn_photo, new org.netbeans.lib.awtextra.AbsoluteConstraints(600, 28, 64, 64));
            absLayout.addLayoutComponent(jLabel63, new org.netbeans.lib.awtextra.AbsoluteConstraints(678, 32, 210, 26));
            absLayout.addLayoutComponent(jLabel64, new org.netbeans.lib.awtextra.AbsoluteConstraints(678, 60, 210, 22));
            absLayout.addLayoutComponent(btn_LoginOut, new org.netbeans.lib.awtextra.AbsoluteConstraints(900, 42, 85, 36));
        }

        Cabecera.revalidate();
        Cabecera.repaint();
    }

    /**
     * Construye dinámicamente las subpestañas del módulo de Reportes:
     * 1. Ventas Realizadas (con tabla y gestión de devoluciones)
     * 2. Compras Realizadas (con tabla y gestión de devoluciones a proveedores)
     * 3. Sueldos y Nómina de Empleados (tarjetas KPI de nómina, tabla y botón de modificar sueldo)
     */
    private void setupReportsModule() {
        jPanel13.removeAll();
        jPanel13.setLayout(new java.awt.BorderLayout());

        subTabReports = new javax.swing.JTabbedPane();
        subTabReports.setFont(new java.awt.Font("Tahoma", 1, 13));

        // Subpanel 1: Ventas Realizadas
        panelVentas = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10));
        panelVentas.setBackground(java.awt.Color.WHITE);
        panelVentas.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 20, 15, 20));
        javax.swing.JLabel lblTitleVentas = new javax.swing.JLabel("Ventas Realizadas  (Doble clic para procesar devolución)");
        lblTitleVentas.setFont(new java.awt.Font("Tahoma", 1, 16));
        panelVentas.add(lblTitleVentas, java.awt.BorderLayout.NORTH);
        table_all_sales.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {},
            new String [] { "Factura Venta", "Cliente", "Empleado", "Total", "Fecha de Venta", "Estado" }
        ) {
            boolean[] canEdit = new boolean [] { false, false, false, false, false, false };
            public boolean isCellEditable(int rowIndex, int columnIndex) { return canEdit [columnIndex]; }
        });
        jScrollPane9.setViewportView(table_all_sales);
        panelVentas.add(jScrollPane9, java.awt.BorderLayout.CENTER);
        subTabReports.addTab("Ventas Realizadas", panelVentas);

        // Subpanel 2: Compras Realizadas
        panelCompras = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10));
        panelCompras.setBackground(java.awt.Color.WHITE);
        panelCompras.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 20, 15, 20));
        javax.swing.JLabel lblTitleCompras = new javax.swing.JLabel("Compras Realizadas  (Doble clic para procesar devolución)");
        lblTitleCompras.setFont(new java.awt.Font("Tahoma", 1, 16));
        panelCompras.add(lblTitleCompras, java.awt.BorderLayout.NORTH);
        table_all_purchases.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {},
            new String [] { "Factura", "Proveedor", "Total de Compra", "Fecha de Compra", "Estado" }
        ) {
            boolean[] canEdit = new boolean [] { false, false, false, false, false };
            public boolean isCellEditable(int rowIndex, int columnIndex) { return canEdit [columnIndex]; }
        });
        jScrollPane8.setViewportView(table_all_purchases);
        panelCompras.add(jScrollPane8, java.awt.BorderLayout.CENTER);
        subTabReports.addTab("Compras Realizadas", panelCompras);

        // Subpanel 3: Sueldos de Empleados
        panelSueldos = new javax.swing.JPanel(new java.awt.BorderLayout(0, 15));
        panelSueldos.setBackground(java.awt.Color.WHITE);
        panelSueldos.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 20, 15, 20));

        // Tarjetas de resumen superior
        javax.swing.JPanel cardSummary = new javax.swing.JPanel(new java.awt.BorderLayout(20, 0));
        cardSummary.setBackground(new java.awt.Color(245, 247, 250));
        cardSummary.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(220, 224, 230), 1, true),
                javax.swing.BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));

        javax.swing.JPanel statsPanel = new javax.swing.JPanel(new java.awt.GridLayout(1, 2, 20, 0));
        statsPanel.setOpaque(false);

        javax.swing.JPanel cardLeft = new javax.swing.JPanel(new java.awt.BorderLayout(0, 4));
        cardLeft.setOpaque(false);
        javax.swing.JLabel lblCard1Title = new javax.swing.JLabel("TOTAL NÓMINA A PAGAR (SUELDOS):");
        lblCard1Title.setFont(new java.awt.Font("Tahoma", 1, 12));
        lblCard1Title.setForeground(new java.awt.Color(100, 110, 120));
        lbl_total_salaries = new javax.swing.JLabel("$ 0.00");
        lbl_total_salaries.setFont(new java.awt.Font("Tahoma", 1, 20));
        lbl_total_salaries.setForeground(new java.awt.Color(40, 167, 69));
        cardLeft.add(lblCard1Title, java.awt.BorderLayout.NORTH);
        cardLeft.add(lbl_total_salaries, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel cardRight = new javax.swing.JPanel(new java.awt.BorderLayout(0, 4));
        cardRight.setOpaque(false);
        javax.swing.JLabel lblCard2Title = new javax.swing.JLabel("TOTAL EMPLEADOS REGISTRADOS:");
        lblCard2Title.setFont(new java.awt.Font("Tahoma", 1, 12));
        lblCard2Title.setForeground(new java.awt.Color(100, 110, 120));
        lbl_count_salaries = new javax.swing.JLabel("0 Empleados");
        lbl_count_salaries.setFont(new java.awt.Font("Tahoma", 1, 20));
        lbl_count_salaries.setForeground(new java.awt.Color(70, 80, 95));
        cardRight.add(lblCard2Title, java.awt.BorderLayout.NORTH);
        cardRight.add(lbl_count_salaries, java.awt.BorderLayout.CENTER);

        statsPanel.add(cardLeft);
        statsPanel.add(cardRight);
        cardSummary.add(statsPanel, java.awt.BorderLayout.CENTER);

        btn_edit_salary = new javax.swing.JButton("Modificar Sueldo");
        btn_edit_salary.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
        btn_edit_salary.setBackground(new java.awt.Color(79, 70, 229));
        btn_edit_salary.setForeground(java.awt.Color.WHITE);
        btn_edit_salary.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btn_edit_salary.setFocusPainted(false);
        cardSummary.add(btn_edit_salary, java.awt.BorderLayout.EAST);

        // Tabla de sueldos
        table_employee_salaries = new javax.swing.JTable();
        table_employee_salaries.setFont(new java.awt.Font("Tahoma", 0, 13));
        table_employee_salaries.setRowHeight(26);
        javax.swing.JScrollPane scrollSalaries = new javax.swing.JScrollPane(table_employee_salaries);

        panelSueldos.add(cardSummary, java.awt.BorderLayout.NORTH);
        panelSueldos.add(scrollSalaries, java.awt.BorderLayout.CENTER);
        subTabReports.addTab("Sueldos y Nómina de Empleados", panelSueldos);

        jPanel13.add(subTabReports, java.awt.BorderLayout.CENTER);
        jPanel13.revalidate();
        jPanel13.repaint();
    }

    /**
     * Construye dinámicamente el módulo visual de Kardex y control de inventarios.
     * Incluye tarjetas KPI, barra de filtrado y búsqueda, tabla detallada de auditoría
     * y el botón para registrar ajustes físicos por diferencias en bodega.
     */
    private void setupKardexModule() {
        // 1. Panel y etiqueta para la barra lateral (Menu)
        jPanelKardex = new javax.swing.JPanel();
        jLabelKardex = new javax.swing.JLabel("Kardex");
        jLabelKardex.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
        jLabelKardex.setForeground(new java.awt.Color(226, 232, 240));
        try {
            java.net.URL iconUrl = getClass().getResource("/Images/subcarpeta.png");
            if (iconUrl != null) {
                jLabelKardex.setIcon(new javax.swing.ImageIcon(iconUrl));
            }
        } catch (Exception ignored) {}

        jPanelKardex.setLayout(new java.awt.BorderLayout(12, 0));
        jPanelKardex.add(jLabelKardex, java.awt.BorderLayout.CENTER);
        Menu.add(jPanelKardex, new org.netbeans.lib.awtextra.AbsoluteConstraints(10, 150, 180, 38));

        // 2. Pestaña principal del Kardex
        jPanelKardexTab = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12));
        jPanelKardexTab.setBackground(new java.awt.Color(248, 250, 252));
        jPanelKardexTab.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 28, 16, 28));

        // 2.1 Contenedor superior (Título + KPIs + Barra de herramientas)
        javax.swing.JPanel pnlTop = new javax.swing.JPanel();
        pnlTop.setOpaque(false);
        pnlTop.setLayout(new javax.swing.BoxLayout(pnlTop, javax.swing.BoxLayout.Y_AXIS));

        // Título descriptivo
        javax.swing.JPanel pnlTitle = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 2));
        pnlTitle.setOpaque(false);
        javax.swing.JLabel lblTitle = new javax.swing.JLabel("Control de Inventario y Movimientos de Mercancía (Kardex)");
        lblTitle.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 17));
        lblTitle.setForeground(new java.awt.Color(30, 41, 59));
        javax.swing.JLabel lblSub = new javax.swing.JLabel("Auditoría permanente de entradas, salidas y ajustes físicos de existencias.");
        lblSub.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));
        lblSub.setForeground(new java.awt.Color(100, 116, 139));
        pnlTitle.add(lblTitle);
        pnlTitle.add(lblSub);

        // Tarjetas resumen KPIs (4 tarjetas)
        javax.swing.JPanel pnlKpis = new javax.swing.JPanel(new java.awt.GridLayout(1, 4, 12, 0));
        pnlKpis.setOpaque(false);
        pnlKpis.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 0, 8, 0));

        lbl_kardex_total_mov = new javax.swing.JLabel("0", javax.swing.SwingConstants.CENTER);
        lbl_kardex_entradas  = new javax.swing.JLabel("0", javax.swing.SwingConstants.CENTER);
        lbl_kardex_salidas   = new javax.swing.JLabel("0", javax.swing.SwingConstants.CENTER);
        lbl_kardex_ajustes   = new javax.swing.JLabel("0", javax.swing.SwingConstants.CENTER);

        pnlKpis.add(createKpiCard("Total Movimientos", lbl_kardex_total_mov, new java.awt.Color(79, 70, 229)));
        pnlKpis.add(createKpiCard("Entradas (Compras/Dev.)", lbl_kardex_entradas, new java.awt.Color(22, 163, 74)));
        pnlKpis.add(createKpiCard("Salidas (Ventas/Dev.)", lbl_kardex_salidas, new java.awt.Color(220, 38, 38)));
        pnlKpis.add(createKpiCard("Ajustes de Bodega", lbl_kardex_ajustes, new java.awt.Color(217, 119, 6)));

        // Barra de búsqueda y acciones
        javax.swing.JPanel pnlToolbar = new javax.swing.JPanel(new java.awt.BorderLayout(10, 0));
        pnlToolbar.setOpaque(false);

        javax.swing.JPanel pnlLeftTools = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        pnlLeftTools.setOpaque(false);

        javax.swing.JLabel lblSearch = new javax.swing.JLabel("Buscar:");
        lblSearch.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));

        txt_search_kardex = new javax.swing.JTextField(14);
        txt_search_kardex.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));
        txt_search_kardex.setToolTipText("Buscar por producto, código o motivo...");

        javax.swing.JLabel lblTipo = new javax.swing.JLabel("Tipo:");
        lblTipo.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));

        cmb_filter_kardex = new javax.swing.JComboBox<>(new String[]{
            "Todos los Movimientos",
            "VENTA",
            "COMPRA",
            "DEVOLUCION CLIENTE",
            "DEVOLUCION PROVEEDOR",
            "AJUSTE INVENTARIO"
        });
        cmb_filter_kardex.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));

        btn_refresh_kardex = new javax.swing.JButton("Refrescar");
        btn_refresh_kardex.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
        btn_refresh_kardex.setBackground(new java.awt.Color(241, 245, 249));
        btn_refresh_kardex.setFocusPainted(false);

        pnlLeftTools.add(lblSearch);
        pnlLeftTools.add(txt_search_kardex);
        pnlLeftTools.add(lblTipo);
        pnlLeftTools.add(cmb_filter_kardex);
        pnlLeftTools.add(btn_refresh_kardex);

        btn_ajuste_inventario = new javax.swing.JButton("+ Ajuste por Inventario Físico");
        btn_ajuste_inventario.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
        btn_ajuste_inventario.setBackground(new java.awt.Color(79, 70, 229));
        btn_ajuste_inventario.setForeground(java.awt.Color.WHITE);
        btn_ajuste_inventario.setFocusPainted(false);
        btn_ajuste_inventario.setToolTipText("Registrar auditoría o ajuste de existencias físicas en bodega");

        pnlToolbar.add(pnlLeftTools, java.awt.BorderLayout.CENTER);
        pnlToolbar.add(btn_ajuste_inventario, java.awt.BorderLayout.EAST);

        pnlTop.add(pnlTitle);
        pnlTop.add(javax.swing.Box.createVerticalStrut(6));
        pnlTop.add(pnlKpis);
        pnlTop.add(javax.swing.Box.createVerticalStrut(6));
        pnlTop.add(pnlToolbar);

        // 2.2 Tabla Kardex con modelo seguro no editable
        String[] columnNames = {
            "ID", "Fecha / Hora", "Código", "Producto", "Tipo Movimiento",
            "Responsable", "Cant.", "Efecto", "Saldo Ant.", "Saldo Post.", "Observación"
        };
        javax.swing.table.DefaultTableModel km = new javax.swing.table.DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        kardex_table = new javax.swing.JTable(km);
        kardex_table.setRowHeight(28);
        kardex_table.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 12));
        kardex_table.setShowGrid(false);
        kardex_table.setIntercellSpacing(new java.awt.Dimension(0, 0));
        kardex_table.setBackground(java.awt.Color.WHITE);
        kardex_table.getTableHeader().setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 12));
        kardex_table.getTableHeader().setPreferredSize(new java.awt.Dimension(0, 32));
        kardex_table.getTableHeader().setReorderingAllowed(false);

        if (kardex_table.getColumnModel().getColumnCount() >= 11) {
            kardex_table.getColumnModel().getColumn(0).setPreferredWidth(45);
            kardex_table.getColumnModel().getColumn(1).setPreferredWidth(125);
            kardex_table.getColumnModel().getColumn(2).setPreferredWidth(65);
            kardex_table.getColumnModel().getColumn(3).setPreferredWidth(135);
            kardex_table.getColumnModel().getColumn(4).setPreferredWidth(120);
            kardex_table.getColumnModel().getColumn(5).setPreferredWidth(115);
            kardex_table.getColumnModel().getColumn(6).setPreferredWidth(48);
            kardex_table.getColumnModel().getColumn(7).setPreferredWidth(68);
            kardex_table.getColumnModel().getColumn(8).setPreferredWidth(78);
            kardex_table.getColumnModel().getColumn(9).setPreferredWidth(78);
            kardex_table.getColumnModel().getColumn(10).setPreferredWidth(160);
        }

        javax.swing.table.DefaultTableCellRenderer centerRenderer = new javax.swing.table.DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        kardex_table.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        kardex_table.getColumnModel().getColumn(1).setCellRenderer(centerRenderer);
        kardex_table.getColumnModel().getColumn(2).setCellRenderer(centerRenderer);
        kardex_table.getColumnModel().getColumn(6).setCellRenderer(centerRenderer);
        kardex_table.getColumnModel().getColumn(8).setCellRenderer(centerRenderer);
        kardex_table.getColumnModel().getColumn(9).setCellRenderer(centerRenderer);

        javax.swing.table.DefaultTableCellRenderer efectoRenderer = new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(
                    javax.swing.JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                java.awt.Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 11));
                if (value != null) {
                    String str = value.toString().toUpperCase();
                    if (str.contains("ENTRADA")) {
                        setForeground(new java.awt.Color(22, 163, 74));
                    } else if (str.contains("SALIDA")) {
                        setForeground(new java.awt.Color(220, 38, 38));
                    } else {
                        setForeground(new java.awt.Color(79, 70, 229));
                    }
                }
                return c;
            }
        };
        kardex_table.getColumnModel().getColumn(7).setCellRenderer(efectoRenderer);

        javax.swing.JScrollPane scrollKardex = new javax.swing.JScrollPane(kardex_table);
        scrollKardex.getViewport().setBackground(java.awt.Color.WHITE);
        scrollKardex.setBackground(java.awt.Color.WHITE);
        scrollKardex.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(226, 232, 240)));

        jPanelKardexTab.add(pnlTop, java.awt.BorderLayout.NORTH);
        jPanelKardexTab.add(scrollKardex, java.awt.BorderLayout.CENTER);

        // 3. Registrar como pestaña 9 en jTabbedPane1
        jTabbedPane1.addTab("Kardex", jPanelKardexTab);
    }

    private javax.swing.JPanel createKpiCard(String title, javax.swing.JLabel lblValue, java.awt.Color accent) {
        javax.swing.JPanel card = new javax.swing.JPanel(new java.awt.BorderLayout(0, 4));
        card.setBackground(java.awt.Color.WHITE);
        card.setBorder(javax.swing.BorderFactory.createCompoundBorder(
            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(226, 232, 240), 1),
            javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));

        javax.swing.JLabel lblTitle = new javax.swing.JLabel(title);
        lblTitle.setFont(new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, 11));
        lblTitle.setForeground(new java.awt.Color(100, 116, 139));

        lblValue.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 17));
        lblValue.setForeground(accent);

        card.add(lblTitle, java.awt.BorderLayout.NORTH);
        card.add(lblValue, java.awt.BorderLayout.CENTER);
        return card;
    }

    /**
     * Moderniza el sidebar del menú con un diseño gamer oscuro, elegante y ordenado.
     * Uniforma el tamaño, alineación, iconos y espaciado de todos los botones de navegación.
     */
    private void setupModernMenu() {
        java.awt.Color menuBg = new java.awt.Color(24, 24, 38);   // #181826 Deep gamer slate
        java.awt.Color logoBg = new java.awt.Color(24, 24, 38);

        Menu.setBackground(menuBg);
        Logo.setBackground(logoBg);

        // Ajustar proporciones de Logo, Menu y Cabecera sin huecos
        if (getContentPane().getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
            org.netbeans.lib.awtextra.AbsoluteLayout rootLayout = 
                    (org.netbeans.lib.awtextra.AbsoluteLayout) getContentPane().getLayout();
            rootLayout.addLayoutComponent(Logo, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 200, 110));
            rootLayout.addLayoutComponent(Menu, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 110, 200, 570));
            rootLayout.addLayoutComponent(Cabecera, new org.netbeans.lib.awtextra.AbsoluteConstraints(200, 0, 1010, 110));
        }

        // Cabecera con tono índigo/morado moderno más vibrante
        Cabecera.setBackground(new java.awt.Color(79, 70, 229)); // #4F46E5 Modern Indigo

        // Arreglo ordenado de paneles y etiquetas del menú (10 módulos incluyendo Kardex)
        javax.swing.JPanel[] menuPanels = {
            jPanelProducts, jPanelPurchases, jPanelSales, jPanelKardex, jPanelCustomers,
            jPanelEmployees, jPanelSupplimers, jPanelCategories, jPanelReports, jPanelSettings
        };
        javax.swing.JLabel[] menuLabels = {
            jLabelProducts, jLabelPurchases, jLabelSales, jLabelKardex, jLabelCustomers,
            jLabelEmployees, jLabelSupplimers, jLabelCategories, jLabelReports, jLabelSettings
        };

        // Uniformar dimensiones y posicionamiento (180x38 px, centrados a x=10)
        int startY = 12;
        int btnHeight = 38;
        int gap = 8;
        int btnWidth = 180;
        int btnX = 10;

        for (int i = 0; i < menuPanels.length; i++) {
            javax.swing.JPanel p = menuPanels[i];
            javax.swing.JLabel l = menuLabels[i];

            int currentY = startY + i * (btnHeight + gap);

            if (Menu.getLayout() instanceof org.netbeans.lib.awtextra.AbsoluteLayout) {
                org.netbeans.lib.awtextra.AbsoluteLayout layout = 
                        (org.netbeans.lib.awtextra.AbsoluteLayout) Menu.getLayout();
                layout.addLayoutComponent(p, new org.netbeans.lib.awtextra.AbsoluteConstraints(btnX, currentY, btnWidth, btnHeight));
            }

            p.setOpaque(false);
            p.setLayout(new java.awt.BorderLayout(12, 0));
            p.removeAll();
            p.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 16, 0, 10));

            l.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 13));
            l.setForeground(new java.awt.Color(226, 232, 240));
            l.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
            l.setIconTextGap(12);

            p.add(l, java.awt.BorderLayout.CENTER);
            p.revalidate();
            p.repaint();
        }

        Menu.revalidate();
        Menu.repaint();
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    private void btn_LoginOutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_LoginOutActionPerformed
         if(evt.getSource()== btn_LoginOut){
           dispose();
           LoginView login = new LoginView();
           login.setVisible(true);
         }
    }//GEN-LAST:event_btn_LoginOutActionPerformed

    private void btn_modify_dataActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_modify_dataActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_modify_dataActionPerformed

    private void txt_email_profileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_email_profileActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_email_profileActionPerformed

    private void txt_phone_profileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_phone_profileActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_phone_profileActionPerformed

    private void txt_address_profileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_address_profileActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_address_profileActionPerformed

    private void txt_id_profileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_id_profileActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_id_profileActionPerformed

    private void btn_delete_categoryActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_delete_categoryActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_delete_categoryActionPerformed

    private void btn_update_categoryActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_update_categoryActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_update_categoryActionPerformed

    private void txt_category_idActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_category_idActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_category_idActionPerformed

    private void txt_search_supplierActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_search_supplierActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_search_supplierActionPerformed

    private void btn_register_supplierActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_register_supplierActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_register_supplierActionPerformed

    private void txt_supplier_idActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_supplier_idActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_supplier_idActionPerformed

    private void txt_supplier_descriptionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_supplier_descriptionActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_supplier_descriptionActionPerformed

    private void txt_supplier_emailActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_supplier_emailActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_supplier_emailActionPerformed

    private void txt_supplier_nameActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_supplier_nameActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_supplier_nameActionPerformed

    private void btn_cancel_employeeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_cancel_employeeActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_cancel_employeeActionPerformed

    private void btn_register_employeeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_register_employeeActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_register_employeeActionPerformed

    private void txt_employee_emailActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_employee_emailActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_employee_emailActionPerformed

    private void txt_employee_telephoneActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_employee_telephoneActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_employee_telephoneActionPerformed

    private void cmb_rolActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmb_rolActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_cmb_rolActionPerformed

    private void txt_employee_usernameActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_employee_usernameActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_employee_usernameActionPerformed

    private void btn_register_customerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_register_customerActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_register_customerActionPerformed

    private void txt_customer_emailActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_customer_emailActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_customer_emailActionPerformed

    private void txt_customer_telephoneActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_customer_telephoneActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_customer_telephoneActionPerformed

    private void txt_customer_addressActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_customer_addressActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_customer_addressActionPerformed

    private void txt_customer_idActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_customer_idActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_customer_idActionPerformed

    private void btn_new_saleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_new_saleActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_new_saleActionPerformed

    private void btn_confirm_saleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_confirm_saleActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_confirm_saleActionPerformed

    private void txt_sale_priceActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_sale_priceActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_sale_priceActionPerformed

    private void txt_sale_total_to_payActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_sale_total_to_payActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_sale_total_to_payActionPerformed

    private void txt_sale_product_codeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_sale_product_codeActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_sale_product_codeActionPerformed

    private void btn_confirm_purchaseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_confirm_purchaseActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_confirm_purchaseActionPerformed

    private void txt_purchase_idActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_purchase_idActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_purchase_idActionPerformed

    private void txt_search_productActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_search_productActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_search_productActionPerformed

    private void btn_activate_productActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_activate_productActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_activate_productActionPerformed

    private void btn_register_productActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btn_register_productActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btn_register_productActionPerformed

    private void txt_product_idActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_product_idActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_product_idActionPerformed

    private void txt_product_unit_priceActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_product_unit_priceActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_product_unit_priceActionPerformed

    private void txt_product_nameActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_product_nameActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_product_nameActionPerformed

    private void txt_product_codeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txt_product_codeActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txt_product_codeActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            logger.log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> {
            Models.Employees guest = new Models.Employees();
            guest.setId(123);
            guest.setFull_name("Johhan Gonzalez");
            guest.setRol("administrador");
            new SystemView(guest).setVisible(true);
        });
    }   
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel Cabecera;
    private javax.swing.JPanel Logo;
    public javax.swing.JPanel Menu;
    public javax.swing.JButton btn_LoginOut;
    public javax.swing.JButton btn_activate_product;
    public javax.swing.JButton btn_add_product_sale;
    public javax.swing.JButton btn_add_product_to_buy;
    public javax.swing.JButton btn_cancel_customer;
    public javax.swing.JButton btn_cancel_employee;
    public javax.swing.JButton btn_cancel_product;
    public javax.swing.JButton btn_cancel_supplier;
    public javax.swing.JButton btn_confirm_purchase;
    public javax.swing.JButton btn_confirm_sale;
    public javax.swing.JButton btn_delete_category;
    public javax.swing.JButton btn_delete_customer;
    public javax.swing.JButton btn_delete_employee;
    public javax.swing.JButton btn_delete_product;
    public javax.swing.JButton btn_delete_supplier;
    public javax.swing.JButton btn_modify_data;
    public javax.swing.JButton btn_new_purchase;
    public javax.swing.JButton btn_new_sale;
    private javax.swing.JButton btn_photo;
    public javax.swing.JButton btn_register_category;
    public javax.swing.JButton btn_register_customer;
    public javax.swing.JButton btn_register_employee;
    public javax.swing.JButton btn_register_product;
    public javax.swing.JButton btn_register_supplier;
    public javax.swing.JButton btn_remove_purchase;
    public javax.swing.JButton btn_remove_sale;
    public javax.swing.JButton btn_update_category;
    public javax.swing.JButton btn_update_customer;
    public javax.swing.JButton btn_update_employee;
    public javax.swing.JButton btn_update_product;
    public javax.swing.JButton btn_update_supplier;
    public javax.swing.JTable categories_table;
    public javax.swing.JComboBox<String> cmb_purchase_supplier;
    public javax.swing.JComboBox<String> cmb_rol;
    public javax.swing.JComboBox<String> cmb_supplier_city;
    public javax.swing.JComboBox<Object> cmd_categories;
    public javax.swing.JTable custormers_table;
    public javax.swing.JTable employees_table;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel16;
    private javax.swing.JLabel jLabel17;
    private javax.swing.JLabel jLabel18;
    private javax.swing.JLabel jLabel19;
    private javax.swing.JLabel jLabel20;
    private javax.swing.JLabel jLabel21;
    private javax.swing.JLabel jLabel22;
    private javax.swing.JLabel jLabel23;
    private javax.swing.JLabel jLabel24;
    private javax.swing.JLabel jLabel25;
    private javax.swing.JLabel jLabel26;
    private javax.swing.JLabel jLabel27;
    private javax.swing.JLabel jLabel28;
    private javax.swing.JLabel jLabel29;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel30;
    private javax.swing.JLabel jLabel31;
    private javax.swing.JLabel jLabel32;
    private javax.swing.JLabel jLabel33;
    private javax.swing.JLabel jLabel34;
    private javax.swing.JLabel jLabel35;
    private javax.swing.JLabel jLabel36;
    private javax.swing.JLabel jLabel37;
    private javax.swing.JLabel jLabel38;
    private javax.swing.JLabel jLabel39;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel40;
    private javax.swing.JLabel jLabel41;
    private javax.swing.JLabel jLabel42;
    private javax.swing.JLabel jLabel43;
    private javax.swing.JLabel jLabel44;
    private javax.swing.JLabel jLabel45;
    private javax.swing.JLabel jLabel46;
    private javax.swing.JLabel jLabel47;
    private javax.swing.JLabel jLabel48;
    private javax.swing.JLabel jLabel49;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel50;
    private javax.swing.JLabel jLabel51;
    private javax.swing.JLabel jLabel52;
    private javax.swing.JLabel jLabel53;
    private javax.swing.JLabel jLabel54;
    private javax.swing.JLabel jLabel55;
    private javax.swing.JLabel jLabel56;
    private javax.swing.JLabel jLabel57;
    private javax.swing.JLabel jLabel58;
    private javax.swing.JLabel jLabel59;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel60;
    private javax.swing.JLabel jLabel61;
    private javax.swing.JLabel jLabel62;
    public javax.swing.JLabel jLabel63;
    public javax.swing.JLabel jLabel64;
    private javax.swing.JLabel jLabel65;
    public javax.swing.JLabel jLabel67;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    public javax.swing.JLabel jLabelCategories;
    public javax.swing.JLabel jLabelCustomers;
    public javax.swing.JLabel jLabelEmployees;
    public javax.swing.JLabel jLabelProducts;
    public javax.swing.JLabel jLabelPurchases;
    public javax.swing.JLabel jLabelReports;
    public javax.swing.JLabel jLabelSales;
    public javax.swing.JLabel jLabelSettings;
    public javax.swing.JLabel jLabelSupplimers;
    public javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel10;
    public javax.swing.JPanel jPanel11;
    private javax.swing.JPanel jPanel12;
    public javax.swing.JPanel jPanel13;
    private javax.swing.JPanel jPanel14;
    public javax.swing.JPanel jPanel15;
    public javax.swing.JPanel jPanel16;
    private javax.swing.JPanel jPanel17;
    private javax.swing.JPanel jPanel2;
    public javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    public javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JPanel jPanel7;
    private javax.swing.JPanel jPanel8;
    private javax.swing.JPanel jPanel9;
    public javax.swing.JPanel jPanelCategories;
    public javax.swing.JPanel jPanelCustomers;
    public javax.swing.JPanel jPanelEmployees;
    public javax.swing.JPanel jPanelProducts;
    public javax.swing.JPanel jPanelPurchases;
    public javax.swing.JPanel jPanelReports;
    public javax.swing.JPanel jPanelSales;
    public javax.swing.JPanel jPanelSettings;
    public javax.swing.JPanel jPanelSupplimers;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane10;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JScrollPane jScrollPane5;
    private javax.swing.JScrollPane jScrollPane6;
    private javax.swing.JScrollPane jScrollPane7;
    private javax.swing.JScrollPane jScrollPane8;
    private javax.swing.JScrollPane jScrollPane9;
    public javax.swing.JTabbedPane jTabbedPane1;
    private javax.swing.JTable jTable2;
    public javax.swing.JTable products_table;
    public javax.swing.JTable purchases_table;
    public javax.swing.JTable sales_table;
    public javax.swing.JTable suppliers_table;
    public javax.swing.JTable table_all_purchases;
    public javax.swing.JTable table_all_sales;
    public javax.swing.JTextField txt_address_profile;
    public javax.swing.JTextField txt_category_id;
    public javax.swing.JTextField txt_category_name;
    public javax.swing.JTextField txt_customer_address;
    public javax.swing.JTextField txt_customer_email;
    public javax.swing.JTextField txt_customer_fullname;
    public javax.swing.JTextField txt_customer_id;
    public javax.swing.JTextField txt_customer_telephone;
    public javax.swing.JTextField txt_email_profile;
    public javax.swing.JTextField txt_employee_address;
    public javax.swing.JTextField txt_employee_email;
    public javax.swing.JTextField txt_employee_fullname;
    public javax.swing.JTextField txt_employee_id;
    public javax.swing.JPasswordField txt_employee_password;
    public javax.swing.JTextField txt_employee_telephone;
    public javax.swing.JTextField txt_employee_username;
    public javax.swing.JTextField txt_id_profile;
    public javax.swing.JTextField txt_name_profile;
    public javax.swing.JPasswordField txt_password_modify;
    public javax.swing.JPasswordField txt_password_modify_confirm;
    public javax.swing.JTextField txt_phone_profile;
    public javax.swing.JTextField txt_product_code;
    public javax.swing.JTextField txt_product_description;
    public javax.swing.JTextField txt_product_id;
    public javax.swing.JTextField txt_product_name;
    public javax.swing.JTextField txt_product_unit_price;
    public javax.swing.JTextField txt_purchase_amount;
    public javax.swing.JTextField txt_purchase_id;
    public javax.swing.JTextField txt_purchase_price;
    public javax.swing.JTextField txt_purchase_product_code;
    public javax.swing.JTextField txt_purchase_product_name;
    public javax.swing.JTextField txt_purchase_subtotal;
    public javax.swing.JTextField txt_purchase_total_to_pay;
    public javax.swing.JTextField txt_sale_customer_id;
    public javax.swing.JTextField txt_sale_customer_name;
    public javax.swing.JTextField txt_sale_price;
    public javax.swing.JTextField txt_sale_product_code;
    public javax.swing.JTextField txt_sale_product_id;
    public javax.swing.JTextField txt_sale_product_name;
    public javax.swing.JTextField txt_sale_quantity;
    public javax.swing.JTextField txt_sale_stock;
    public javax.swing.JTextField txt_sale_subtotal;
    public javax.swing.JTextField txt_sale_total_to_pay;
    public javax.swing.JTextField txt_search_category;
    public javax.swing.JTextField txt_search_customers;
    public javax.swing.JTextField txt_search_employee;
    public javax.swing.JTextField txt_search_product;
    public javax.swing.JTextField txt_search_supplier;
    public javax.swing.JTextField txt_supplier_addres;
    public javax.swing.JTextField txt_supplier_description;
    public javax.swing.JTextField txt_supplier_email;
    public javax.swing.JTextField txt_supplier_id;
    public javax.swing.JTextField txt_supplier_name;
    public javax.swing.JTextField txt_supplier_telephone;
    // End of variables declaration//GEN-END:variables

    // ==============================================================
    // VARIABLES PERSONALIZADAS DEL SISTEMA (Kardex, Fotos, Nómina, Reportes)
    // Declaradas fuera del bloque autogenerado por NetBeans GUI Builder
    // para evitar que se borren al abrir o guardar el diseñador visual.
    // ==============================================================
    public javax.swing.JTextField txt_employee_salary;
    public javax.swing.JTable table_employee_salaries;
    public javax.swing.JButton btn_edit_salary;
    public javax.swing.JLabel lbl_total_salaries;
    public javax.swing.JLabel lbl_count_salaries;
    public javax.swing.JTabbedPane subTabReports;
    public javax.swing.JPanel panelVentas;
    public javax.swing.JPanel panelCompras;
    public javax.swing.JPanel panelSueldos;

    public javax.swing.JLabel lbl_product_photo;
    public javax.swing.JButton btn_upload_product_photo;
    public javax.swing.JButton btn_remove_product_photo;
    public javax.swing.JPanel pnl_product_photo;

    public javax.swing.JPanel jPanelKardex;
    public javax.swing.JLabel jLabelKardex;
    public javax.swing.JPanel jPanelKardexTab;
    public javax.swing.JTable kardex_table;
    public javax.swing.JTextField txt_search_kardex;
    public javax.swing.JComboBox<String> cmb_filter_kardex;
    public javax.swing.JButton btn_ajuste_inventario;
    public javax.swing.JButton btn_refresh_kardex;
    public javax.swing.JLabel lbl_kardex_total_mov;
    public javax.swing.JLabel lbl_kardex_entradas;
    public javax.swing.JLabel lbl_kardex_salidas;
    public javax.swing.JLabel lbl_kardex_ajustes;
    public Controllers.KardexController kardexController;

    public class jLabelSettings {

        public jLabelSettings() {
        }
    }
}
