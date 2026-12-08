package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ra.demo.model.entity.Medicine;

import java.util.List;

public interface MedicineService {
    Page<Medicine> getAll(String search, Pageable pageable);
    List<Medicine> listAll();
    Medicine getById(Long id);
    Medicine create(Medicine m);
    Medicine update(Long id, Medicine m);
    void delete(Long id);
}
