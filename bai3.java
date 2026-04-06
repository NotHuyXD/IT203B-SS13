import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class HospitalDischargeManager {

    public void xuatVienVaThanhToan(int maBenhNhan, double tienVienPhi) {
        Connection conn = null;
        PreparedStatement psCheck = null;
        PreparedStatement psUpdateBalance = null;
        PreparedStatement psUpdateBed = null;
        PreparedStatement psUpdatePatient = null;
        ResultSet rs = null;

        try {
            conn = DatabaseManager.getConnection(); // Giả định class DatabaseManager đã tồn tại

            // Bắt đầu Giao dịch (Transaction)
            conn.setAutoCommit(false);

            // =====================================================================
            // THAO TÁC 0: KIỂM TRA SỐ DƯ
            // =====================================================================
            String sqlCheckBalance = "SELECT balance FROM Patient_Account WHERE patient_id = ?";
            psCheck = conn.prepareStatement(sqlCheckBalance);
            psCheck.setInt(1, maBenhNhan);
            rs = psCheck.executeQuery();

            if (rs.next()) {
                double soDuHienTai = rs.getDouble("balance");

                // CHÚ THÍCH XỬ LÝ BẪY 1 (Thiếu tiền):
                // Lấy số dư thực tế từ DB lên kiểm tra. Nếu số dư nhỏ hơn viện phí cần trừ,
                // ta chủ động ném ra ngoại lệ. Hành động này chặn đứng việc chạy tiếp các dòng
                // code bên dưới, đẩy thẳng luồng xử lý xuống khối catch để kích hoạt Rollback.
                if (soDuHienTai < tienVienPhi) {
                    throw new SQLException("BẪY 1 - LỖI LOGIC: Số dư tạm ứng không đủ! Cần: "
                            + tienVienPhi + ", Hiện có: " + soDuHienTai);
                }
            } else {
                throw new SQLException("LỖI DỮ LIỆU: Bệnh nhân không tồn tại ngay từ khâu kiểm tra số dư!");
            }

            // =====================================================================
            // THAO TÁC 1: TRỪ TIỀN VIỆN PHÍ
            // =====================================================================
            String sqlUpdateBalance = "UPDATE Patient_Account SET balance = balance - ? WHERE patient_id = ?";
            psUpdateBalance = conn.prepareStatement(sqlUpdateBalance);
            psUpdateBalance.setDouble(1, tienVienPhi);
            psUpdateBalance.setInt(2, maBenhNhan);

            // CHÚ THÍCH XỬ LÝ BẪY 2 (Row Affected = 0):
            // Thay vì chỉ gọi executeUpdate() một cách vô tri, ta hứng lại số lượng dòng bị thay đổi.
            // Nếu bằng 0 (có thể do maBenhNhan truyền vào bị sai), ta chủ động ném ngoại lệ
            // để Rollback, tránh việc giao dịch ảo được Commit thành công.
            int rowBalance = psUpdateBalance.executeUpdate();
            if (rowBalance == 0) {
                throw new SQLException("BẪY 2 - DỮ LIỆU ẢO: Trừ tiền thất bại do mã bệnh nhân không hợp lệ!");
            }

            // =====================================================================
            // THAO TÁC 2: GIẢI PHÓNG GIƯỜNG BỆNH
            // =====================================================================
            String sqlUpdateBed = "UPDATE Beds SET status = 'Trống' WHERE patient_id = ?";
            psUpdateBed = conn.prepareStatement(sqlUpdateBed);
            psUpdateBed.setInt(1, maBenhNhan);

            // Tương tự, tiếp tục áp dụng Bẫy 2 cho thao tác giải phóng giường
            int rowBed = psUpdateBed.executeUpdate();
            if (rowBed == 0) {
                throw new SQLException("BẪY 2 - DỮ LIỆU ẢO: Cập nhật giường bệnh thất bại!");
            }

            // =====================================================================
            // THAO TÁC 3: CẬP NHẬT TRẠNG THÁI BỆNH NHÂN
            // =====================================================================
            String sqlUpdatePatient = "UPDATE Patients SET status = 'Đã xuất viện' WHERE patient_id = ?";
            psUpdatePatient = conn.prepareStatement(sqlUpdatePatient);
            psUpdatePatient.setInt(1, maBenhNhan);

            // Tiếp tục áp dụng Bẫy 2 cho thao tác thay đổi trạng thái hồ sơ
            int rowPatient = psUpdatePatient.executeUpdate();
            if (rowPatient == 0) {
                throw new SQLException("BẪY 2 - DỮ LIỆU ẢO: Cập nhật trạng thái bệnh nhân thất bại!");
            }

            // =====================================================================
            // XÁC NHẬN GIAO DỊCH
            // =====================================================================
            conn.commit();
            System.out.println("✅ THÀNH CÔNG: Đã thanh toán và xử lý xuất viện cho bệnh nhân mã " + maBenhNhan);

        } catch (SQLException e) {
            System.err.println("❌ GIAO DỊCH THẤT BẠI: " + e.getMessage());

            if (conn != null) {
                try {
                    conn.rollback();
                    System.out.println("🔄 ĐÃ HOÀN TÁC (ROLLBACK): Toàn bộ dữ liệu được giữ nguyên, tiền bệnh nhân không bị trừ sai.");
                } catch (SQLException ex) {
                    System.err.println("⚠️ LỖI NGHIÊM TRỌNG: Không thể hoàn tác dữ liệu! " + ex.getMessage());
                }
            }
        } finally {
            // Đóng toàn bộ tài nguyên để tránh rò rỉ bộ nhớ
            try {
                if (rs != null) rs.close();
                if (psCheck != null) psCheck.close();
                if (psUpdateBalance != null) psUpdateBalance.close();
                if (psUpdateBed != null) psUpdateBed.close();
                if (psUpdatePatient != null) psUpdatePatient.close();
                if (conn != null) {
                    conn.setAutoCommit(true); // Trả lại trạng thái mặc định của hệ thống trước khi đóng
                    conn.close();
                }
            } catch (SQLException e) {
                System.err.println("Lỗi khi dọn dẹp tài nguyên: " + e.getMessage());
            }
        }
    }
}