package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.FragmentDocument;

import java.util.List;

public interface FragmentDocumentRepository extends JpaRepository<FragmentDocument, Long> {

    @EntityGraph(attributePaths = {"document"})
    List<FragmentDocument> findByDocumentActivTrueOrderByDocumentIdAscOrdineAsc();
}
