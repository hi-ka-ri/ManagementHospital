package ra.demo.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.entity.Medicine;
import ra.demo.repository.MedicineRepository;
import ra.demo.service.MedicineService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MedicineServiceImpl implements MedicineService {
    private final MedicineRepository repository;

    @Override
    public Page<Medicine> getAll(String search, Pageable pageable) {
        return repository.search(search, pageable);
    }

    @Override
    public List<Medicine> listAll() {
        return repository.findAll();
    }

    @Override
    public Medicine getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thuốc với mã ID: " + id));
    }

    @Override
    @Transactional
    public Medicine create(Medicine m) {
        if (repository.existsByName(m.getName().trim())) {
            throw new ConflictException("Tên thuốc đã tồn tại trong kho");
        }
        m.setName(m.getName().trim());
        return repository.save(m);
    }

    @Override
    @Transactional
    public Medicine update(Long id, Medicine m) {
        Medicine existing = getById(id);
        if (!existing.getName().equalsIgnoreCase(m.getName().trim()) && repository.existsByName(m.getName().trim())) {
            throw new ConflictException("Tên thuốc mới đã tồn tại trong kho");
        }
        existing.setName(m.getName().trim());
        existing.setUnit(m.getUnit().trim());
        existing.setQuantity(m.getQuantity());
        existing.setPrice(m.getPrice());
        if (m.getMinStock() > 0) {
            existing.setMinStock(m.getMinStock());
        }
        return repository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Medicine existing = getById(id);
        repository.delete(existing);
    }
}
