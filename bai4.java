import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DashboardService {

    public List<BenhNhanDTO> getDashboardData() {
        // Dùng LinkedHashMap để gom nhóm bệnh nhân mà vẫn giữ nguyên thứ tự truy vấn từ Database
        Map<Integer, BenhNhanDTO> patientMap = new LinkedHashMap<>();

        // CÂU LỆNH GIẢI QUYẾT BẪY 1 & 2:
        // Lấy tất cả bằng 1 lệnh duy nhất. Dùng LEFT JOIN để không bỏ sót bệnh nhân chưa có dịch vụ.
        String sql = "SELECT b.maBenhNhan, b.tenBenhNhan, " +
                "d.maDichVu, d.tenDichVu " +
                "FROM BenhNhan b " +
                "LEFT JOIN DichVuSuDung d ON b.maBenhNhan = d.maBenhNhan";

        try (Connection conn = DatabaseManager.getConnection(); // Cần có class DatabaseManager
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                // 1. Trích xuất thông tin Bệnh nhân
                int maBN = rs.getInt("maBenhNhan");

                // Nếu Map chưa có Bệnh nhân này -> Lần đầu tiên đọc thấy -> Tạo mới và đưa vào Map
                BenhNhanDTO bnDTO = patientMap.get(maBN);
                if (bnDTO == null) {
                    bnDTO = new BenhNhanDTO();
                    bnDTO.setMaBenhNhan(maBN);
                    bnDTO.setTenBenhNhan(rs.getString("tenBenhNhan"));
                    bnDTO.setDsDichVu(new ArrayList<>()); // Khởi tạo List rỗng để tránh NullPointerException

                    patientMap.put(maBN, bnDTO);
                }

                // 2. GIẢI QUYẾT BẪY 2: Kiểm tra dữ liệu ảo do LEFT JOIN sinh ra
                // Lấy mã dịch vụ bằng getString để dễ check null (getInt() mặc định trả về 0 nếu null, dễ gây lỗi logic)
                String maDVStr = rs.getString("maDichVu");

                if (maDVStr != null) {
                    // Chỉ add dịch vụ vào danh sách khi bệnh nhân thực sự có dịch vụ
                    DichVu dv = new DichVu();
                    dv.setMaDichVu(Integer.parseInt(maDVStr));
                    dv.setTenDichVu(rs.getString("tenDichVu"));

                    bnDTO.getDsDichVu().add(dv);
                }
            }
        } catch (SQLException e) {
            System.err.println("Lỗi nghiêm trọng khi truy xuất Dashboard: " + e.getMessage());
        }

        // Chuyển đổi các values từ Map sang List để trả về cho Frontend
        return new ArrayList<>(patientMap.values());
    }
}