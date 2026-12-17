package com.pharmacy.medicine.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.medicine.dto.MedicineForm;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.entity.MedicineCategory;
import com.pharmacy.medicine.repository.MedicineCategoryRepository;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Business logic for the medicine catalogue of one pharmacy. */
@Service
public class MedicineService {

    public static final List<String> DOSAGE_FORMS = List.of(
            "Tablet", "Capsule", "Syrup", "Injection", "Ointment / Cream",
            "Drops", "Inhaler", "Powder", "Other");

    private final MedicineRepository medicineRepository;
    private final MedicineCategoryRepository categoryRepository;
    private final PharmacyRepository pharmacyRepository;

    public MedicineService(MedicineRepository medicineRepository,
                           MedicineCategoryRepository categoryRepository,
                           PharmacyRepository pharmacyRepository) {
        this.medicineRepository = medicineRepository;
        this.categoryRepository = categoryRepository;
        this.pharmacyRepository = pharmacyRepository;
    }

    public List<MedicineCategory> categories() {
        return categoryRepository.findAllByOrderByNameAsc();
    }

    public boolean categoryExists(Long id) {
        return categoryRepository.existsById(id);
    }

    public boolean isValidDosageForm(String form) {
        return DOSAGE_FORMS.contains(form);
    }

    /** Loads a medicine ONLY if it belongs to this pharmacy. */
    public Medicine getForPharmacy(Long medicineId, Long pharmacyId) {
        return medicineRepository.findByIdAndPharmacyId(medicineId, pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medicine not found"));
    }

    /** True if another medicine with the same name + strength + form already exists. */
    public boolean duplicateExists(Long pharmacyId, MedicineForm form, Long ignoreMedicineId) {
        List<Medicine> same = medicineRepository
                .findByPharmacyIdAndNameIgnoreCaseAndStrengthIgnoreCaseAndDosageForm(
                        pharmacyId, form.getName().trim(), form.getStrength().trim(), form.getDosageForm());
        return same.stream().anyMatch(m -> ignoreMedicineId == null || !m.getId().equals(ignoreMedicineId));
    }

    @Transactional
    public Medicine create(Long pharmacyId, MedicineForm form) {
        Medicine medicine = new Medicine();
        medicine.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        copyFields(form, medicine);
        return medicineRepository.save(medicine);
    }

    @Transactional
    public Medicine update(Long pharmacyId, Long medicineId, MedicineForm form) {
        Medicine medicine = getForPharmacy(medicineId, pharmacyId);
        copyFields(form, medicine);
        return medicineRepository.save(medicine);
    }

    private void copyFields(MedicineForm form, Medicine medicine) {
        medicine.setCategory(categoryRepository.getReferenceById(form.getCategoryId()));
        medicine.setName(form.getName().trim());
        medicine.setGenericName(blankToNull(form.getGenericName()));
        medicine.setStrength(form.getStrength().trim());
        medicine.setDosageForm(form.getDosageForm());
        medicine.setManufacturer(blankToNull(form.getManufacturer()));
        medicine.setRequiresPrescription(form.isRequiresPrescription());
        medicine.setCritical(form.isCritical());
        medicine.setReorderLevel(form.getReorderLevel());
        medicine.setBarcode(blankToNull(form.getBarcode()));
        medicine.setActive(form.isActive());
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
