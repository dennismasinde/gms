package io.madden.domain;

public interface MaintenanceLogRepository extends org.springframework.data.jpa.repository.JpaRepository<MaintenanceLog, Long> {
    java.util.List<MaintenanceLog> findByEquipmentOrderByVisitDateDesc(Equipment equipment);
}
