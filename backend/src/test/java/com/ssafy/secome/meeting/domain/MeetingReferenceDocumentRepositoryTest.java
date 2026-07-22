package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class MeetingReferenceDocumentRepositoryTest {

    @Autowired
    private MeetingReferenceDocumentRepository referenceDocumentRepository;

    @Test
    @DisplayName("연관 문서를 저장하고 회의별로 조회한다")
    void 저장_후_회의별_조회() {
        UUID docA = UUID.randomUUID();
        UUID docB = UUID.randomUUID();
        referenceDocumentRepository.saveAll(List.of(
                MeetingReferenceDocument.create(10L, docA),
                MeetingReferenceDocument.create(10L, docB),
                MeetingReferenceDocument.create(11L, UUID.randomUUID())));

        List<MeetingReferenceDocument> found = referenceDocumentRepository.findByMeetingId(10L);

        assertThat(found)
                .extracting(MeetingReferenceDocument::getDocumentId)
                .containsExactlyInAnyOrder(docA, docB);
    }

    @Test
    @DisplayName("회의별로 연관 문서를 삭제한다")
    void 회의별_삭제() {
        referenceDocumentRepository.saveAll(List.of(
                MeetingReferenceDocument.create(10L, UUID.randomUUID()),
                MeetingReferenceDocument.create(11L, UUID.randomUUID())));

        referenceDocumentRepository.deleteByMeetingId(10L);

        assertThat(referenceDocumentRepository.findByMeetingId(10L)).isEmpty();
        assertThat(referenceDocumentRepository.findByMeetingId(11L)).hasSize(1);
    }

    @Test
    @DisplayName("저장한 documentId(UUID)가 그대로 조회된다")
    void UUID_왕복() {
        UUID documentId = UUID.randomUUID();
        referenceDocumentRepository.save(MeetingReferenceDocument.create(10L, documentId));

        List<MeetingReferenceDocument> found = referenceDocumentRepository.findByMeetingId(10L);

        assertThat(found).singleElement()
                .extracting(MeetingReferenceDocument::getDocumentId)
                .isEqualTo(documentId);
    }
}
