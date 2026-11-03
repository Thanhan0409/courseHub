from pathlib import Path
from docx import Document
from docx.text.paragraph import Paragraph
from docx.oxml import OxmlElement

source = Path(r'D:\Desktop\CourseHub\Doc\CourseHub_Plan_Draft (1).docx')
output = Path(r'D:\Desktop\CourseHub\Project\courseHub\outputs\CourseHub_Plan_Vue3_Oracle.docx')
output.parent.mkdir(exist_ok=True)
doc = Document(source)

def paragraphs():
    yield from doc.paragraphs
    for table in doc.tables:
        for row in table.rows:
            for cell in row.cells:
                yield from cell.paragraphs

def replace(p, text):
    if p.runs:
        p.runs[0].text = text
        for run in p.runs[1:]:
            run.text = ''
    else:
        p.add_run(text)

exact = {
    'Bản đề xuất phạm vi và lộ trình để duyệt trước khi thiết kế chi tiết': 'Bản kế hoạch cập nhật công nghệ Vue 3 và Oracle Database',
    'Bản dự thảo cập nhật theo lựa chọn của bạn, chờ duyệt': 'Đã cập nhật lựa chọn Vue 3 + Pinia và Oracle Database; còn các quyết định tích hợp ở phần 10.',
    '28 tháng 10 năm 2026': 'Lập ngày 28 tháng 10 năm 2026; cập nhật ngày 03 tháng 11 năm 2026',
    'React + TypeScript + Vite + Redux; Java + Spring Boot REST API; PostgreSQL + Spring Data JPA (Hibernate)': 'Vue 3 + TypeScript + Vite + Vue Router + Pinia; Java + Spring Boot REST API; Oracle Database + Spring Data JPA (Hibernate); PL/SQL Developer để làm việc với database.',
    'React + TypeScript + Vite. Redux Toolkit quản lý session, vai trò và state dùng chung; RTK Query hoặc lớp API riêng quản lý request/cache.': 'Vue 3 + TypeScript + Vite, ưu tiên Composition API và <script setup>. Vue Router quản lý điều hướng; Pinia quản lý session, vai trò và state dùng chung. Lớp API riêng quản lý HTTP request, xác thực và xử lý lỗi; bổ sung cơ chế cache khi cần.',
    'PostgreSQL + Spring Data JPA (Hibernate); quản lý schema bằng Flyway với các migration được lưu trong repository. Dùng giao dịch database khi xác nhận thanh toán và tạo ghi danh.': 'Oracle Database + Spring Data JPA (Hibernate). PL/SQL Developer dùng để xem dữ liệu, chạy SQL và phát triển đối tượng database. Quản lý schema bằng Flyway với migration dành cho Oracle lưu trong repository. Dùng transaction khi xác nhận thanh toán và tạo ghi danh.',
    'Khởi tạo repository, frontend/backend, PostgreSQL, auth, role, cấu hình môi trường và CI cơ bản.': 'Thiết lập Vue 3 + TypeScript + Vite + Vue Router + Pinia; giữ backend Java + Spring Boot. Khởi tạo Oracle, schema ứng dụng, Oracle JDBC và Flyway; kết nối PL/SQL Developer; hoàn thiện auth, role, cấu hình môi trường và CI cơ bản.',
    'Đăng nhập đúng vai trò; API và frontend chạy được.': 'Frontend và API chạy được; đăng nhập đúng vai trò; backend kết nối Oracle; migration và thao tác lưu/đọc dữ liệu hoạt động đúng.',
    'Kiểm thử thành công, thất bại, lặp callback và sai số tiền.': 'Kiểm thử trên Oracle: thành công, thất bại, lặp callback và sai số tiền; cập nhật đơn hàng và ghi danh cùng transaction, không cấp quyền hoặc ghi doanh thu trùng.',
    'Kiểm thử, sửa lỗi bảo mật, Docker hóa, tài liệu, deploy môi trường demo.': 'Kiểm thử, sửa lỗi bảo mật, Docker hóa các thành phần phù hợp; chuẩn bị Oracle cho môi trường demo, cấu hình kết nối và secret; hoàn thiện tài liệu và deploy.',
    'Có README, dữ liệu demo và luồng demo đầu-cuối.': 'Có README cho Vue, Spring Boot và Oracle; có migration, dữ liệu demo và luồng demo đầu-cuối; xác nhận môi trường Oracle và điều kiện sử dụng phù hợp.',
}
counts = {k: 0 for k in exact}
for p in list(paragraphs()):
    if p.text in exact:
        old = p.text
        replace(p, exact[old])
        counts[old] += 1
    elif 'PostgreSQL' in p.text:
        replace(p, p.text.replace('PostgreSQL', 'Oracle Database'))

assert all(counts.values()), counts

def insert_after(p, text):
    el = OxmlElement('w:p')
    p._p.addnext(el)
    new = Paragraph(el, p._parent)
    new.style = doc.styles['Normal']
    new.add_run(text)
    return new

anchor = next(p for p in doc.paragraphs if p.text.startswith('Đã chọn Cloudinary vì'))
notes = [
    'Nguyên tắc giữ backend: giữ Java, Spring Boot REST API, Spring Security, Spring Data JPA và các service nghiệp vụ. Việc đổi database yêu cầu điều chỉnh driver, datasource, mapping và SQL; không yêu cầu chuyển nghiệp vụ sang PL/SQL. Frontend tiếp tục giao tiếp qua REST API và không truy cập database trực tiếp.',
    'PL/SQL Developer là công cụ phát triển và quản lý Oracle, không thay thế Oracle Database hoặc Flyway. Backend kết nối Oracle trực tiếp qua JDBC. Thay đổi cấu trúc bảng cần được ghi thành migration để tái tạo được môi trường; không chỉ sửa thủ công trong công cụ quản lý.',
    'Trước khi triển khai, chốt phiên bản và edition Oracle, môi trường local/test/demo, tài nguyên và điều kiện sử dụng. Chọn Oracle JDBC, Hibernate và Flyway tương thích; khai báo dependency hỗ trợ Oracle của Flyway theo phiên bản được dùng. Cấu hình host, port, service name và tài khoản ứng dụng riêng qua biến môi trường.',
    'Rà soát ánh xạ ID/sequence hoặc identity, số tiền với precision/scale rõ ràng, boolean theo phiên bản Oracle, thời gian/múi giờ, văn bản dài và tiếng Việt. Oracle hiện coi chuỗi rỗng là NULL; cần thống nhất validation và dữ liệu tùy chọn. Tránh tên bảng/cột xung đột từ khóa; rà soát SQL riêng cho database, tìm kiếm và phân trang.',
    'Giữ nguyên toàn bộ vai trò, nghiệp vụ, phạm vi MVP và các tích hợp đã thống nhất. Vue Router và Pinia hỗ trợ điều hướng và trạng thái giao diện; kiểm tra quyền sở hữu, ghi danh và các quyết định thanh toán vẫn được thực hiện ở backend.'
]
for note in notes:
    anchor = insert_after(anchor, note)

anchor = next(p for p in doc.paragraphs if p.text.startswith('Frontend test cho form'))
insert_after(anchor, 'Kiểm thử tích hợp trên Oracle cho mapping dữ liệu, khóa và ràng buộc duy nhất, tìm kiếm/phân trang, tiếng Việt, NULL/chuỗi rỗng, số tiền và thời gian. Kiểm thử transaction rollback và thông báo thanh toán lặp/đồng thời để không tạo trùng PaymentEvent, ghi danh hoặc doanh thu.')

anchor = next(p for p in doc.paragraphs if p.text.startswith('Có môi trường local, test/sandbox'))
insert_after(anchor, 'Dùng Oracle ở môi trường kiểm thử tích hợp quan trọng để phát hiện khác biệt SQL và transaction. Tài khoản database của ứng dụng không dùng quyền quản trị; tài khoản chạy migration được cấp quyền phù hợp. Backup và hướng dẫn phục hồi dữ liệu demo được ghi trong tài liệu vận hành.')

# Explicitly record the agreed stack in the decisions table.
decision_table = doc.tables[6]
assert decision_table.cell(0, 0).text == 'Mục'
for title, proposal, decision in [
    ('Frontend', 'Vue 3 + TypeScript + Vite + Vue Router + Pinia.', 'Đã chọn Vue 3 + Pinia; không dùng React + Redux cho CourseHub.'),
    ('Database và công cụ', 'Oracle Database + Spring Data JPA (Hibernate); Flyway quản lý schema; PL/SQL Developer để làm việc với Oracle.', 'Đã chọn Oracle Database và PL/SQL Developer; cần chốt phiên bản/edition và môi trường triển khai.'),
    ('Backend và nghiệp vụ', 'Giữ Java + Spring Boot REST API và toàn bộ nghiệp vụ, phạm vi MVP đã thống nhất.', 'Đã thống nhất giữ backend và nghiệp vụ; điều chỉnh phần lưu trữ để tương thích Oracle.')
]:
    row = decision_table.add_row()
    for cell, text in zip(row.cells, (title, proposal, decision)):
        cell.text = text

anchor = next(p for p in doc.paragraphs if p.text.startswith('Các lựa chọn sản phẩm ở phần 10'))
insert_after(anchor, 'Stack phát triển được cập nhật thành Vue 3 + TypeScript + Vite + Vue Router + Pinia, Java + Spring Boot REST API và Oracle Database. Chốt phiên bản/edition Oracle và môi trường triển khai trước khi thiết lập lớp dữ liệu; các nghiệp vụ và phạm vi sản phẩm được giữ nguyên.')

# Extend the existing reference list without changing product integration choices.
for text in [
    'Vue 3 — https://vuejs.org/guide/introduction.html',
    'Pinia — https://pinia.vuejs.org/introduction.html',
    'Vue Router — https://router.vuejs.org/',
    'Oracle JDBC — https://www.oracle.com/database/technologies/faq-jdbc.html',
    'Oracle NULL — https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/Nulls.html',
    'Flyway Oracle — https://documentation.red-gate.com/flyway/reference/database-driver-reference/oracle-database'
]:
    doc.add_paragraph(text)

# Keep table headings repeated when the expanded tables cross a page.
for table in doc.tables:
    trpr = table.rows[0]._tr.get_or_add_trPr()
    if trpr.find('{http://schemas.openxmlformats.org/wordprocessingml/2006/main}tblHeader') is None:
        trpr.append(OxmlElement('w:tblHeader'))

doc.save(output)
check = Document(output)
all_text = '\n'.join(p.text for p in paragraphs())
assert 'PostgreSQL' not in all_text
assert 'RTK Query' not in all_text
assert 'Vue 3 + TypeScript + Vite + Vue Router + Pinia' in all_text
print(output)
print('Updated exact passages:', sum(counts.values()))
print('Paragraphs:', len(check.paragraphs), 'Tables:', len(check.tables))
