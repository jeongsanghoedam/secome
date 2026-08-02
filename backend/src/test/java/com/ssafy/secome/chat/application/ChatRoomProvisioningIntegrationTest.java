package com.ssafy.secome.chat.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.chat.domain.ChatMessage;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoom;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import com.ssafy.secome.project.application.AddProjectMemberCommand;
import com.ssafy.secome.project.application.CreateProjectCommand;
import com.ssafy.secome.project.application.ProjectCreationService;
import com.ssafy.secome.project.application.ProjectMemberService;
import com.ssafy.secome.project.application.RemoveProjectMemberCommand;
import com.ssafy.secome.project.domain.Project;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로젝트 멤버십과 채팅방 멤버십이 실제로 함께 움직이는지 — 이 동기화가 명시적 멤버 테이블의
 * 유지 비용이고, 빠뜨리기 가장 쉬운 지점이다.
 */
@SpringBootTest
@Transactional
class ChatRoomProvisioningIntegrationTest {

    @Autowired
    private ProjectCreationService projectCreationService;

    @Autowired
    private ProjectMemberService projectMemberService;

    @Autowired
    private ChatRoomProvisioningService chatRoomProvisioningService;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long leaderId;
    private Long newMemberId;

    @BeforeEach
    void 회원_준비() {
        leaderId = memberRepository.save(
                Member.register("google", "p-1", "p1@test.com", "리더", null)).getId();
        newMemberId = memberRepository.save(
                Member.register("google", "p-2", "p2@test.com", "팀원", null)).getId();
    }

    @Test
    @DisplayName("프로젝트를 만들면 기본 채팅방이 생기고 생성자가 멤버가 된다")
    void 생성_동기화() {
        Long projectId = 프로젝트_생성();

        ChatRoom chatRoom = chatRoomRepository.findByProjectId(projectId).orElseThrow();
        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoom.getId(), leaderId)).isTrue();
    }

    @Test
    @DisplayName("프로젝트에 멤버를 추가하면 채팅방 멤버가 된다")
    void 추가_동기화() {
        Long projectId = 프로젝트_생성();

        projectMemberService.addMembers(new AddProjectMemberCommand(projectId, leaderId, List.of(newMemberId)));

        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomIdOf(projectId), newMemberId))
                .isTrue();
    }

    @Test
    @DisplayName("프로젝트에서 내보내면 채팅방 멤버도 사라진다 — 안 하면 나간 사람이 계속 채팅을 본다")
    void 제거_동기화() {
        Long projectId = 프로젝트_생성();
        projectMemberService.addMembers(new AddProjectMemberCommand(projectId, leaderId, List.of(newMemberId)));

        projectMemberService.removeMember(new RemoveProjectMemberCommand(projectId, leaderId, newMemberId));

        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomIdOf(projectId), newMemberId))
                .isFalse();
    }

    @Test
    @DisplayName("이미 채팅방 멤버면 추가해도 줄이 늘지 않는다")
    void 중복_추가_무해() {
        Long projectId = 프로젝트_생성();

        chatRoomProvisioningService.addMember(projectId, leaderId);

        assertThat(chatRoomMemberRepository.findByMemberId(leaderId)).hasSize(1);
    }

    @Test
    @DisplayName("채팅방 멤버가 아닌 사람을 제거해도 조용히 지나간다")
    void 없는_멤버_제거_무해() {
        Long projectId = 프로젝트_생성();

        chatRoomProvisioningService.removeMember(projectId, newMemberId);

        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomIdOf(projectId), leaderId)).isTrue();
    }

    @Test
    @DisplayName("메시지 있는 방에 합류하면 그 시점 마지막 메시지에서 읽음이 시작된다 — 합류 이전 대화는 안 읽은 수에 안 잡힌다")
    void 합류_읽음_시작_위치() {
        Long projectId = 프로젝트_생성();
        Long chatRoomId = chatRoomIdOf(projectId);
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaderId, "첫 마디"));
        Long lastMessageId = chatMessageRepository.save(ChatMessage.send(chatRoomId, leaderId, "둘째 마디")).getId();

        projectMemberService.addMembers(new AddProjectMemberCommand(projectId, leaderId, List.of(newMemberId)));

        assertThat(memberRowOf(chatRoomId, newMemberId).getLastReadMessageId()).isEqualTo(lastMessageId);
    }

    @Test
    @DisplayName("메시지 없는 방에 합류하면 읽음 위치가 NULL 이다 — 프로젝트 생성 직후의 리더도 같다")
    void 빈_방_합류_읽음_위치_없음() {
        Long projectId = 프로젝트_생성();
        Long chatRoomId = chatRoomIdOf(projectId);

        projectMemberService.addMembers(new AddProjectMemberCommand(projectId, leaderId, List.of(newMemberId)));

        assertThat(memberRowOf(chatRoomId, leaderId).getLastReadMessageId()).isNull();
        assertThat(memberRowOf(chatRoomId, newMemberId).getLastReadMessageId()).isNull();
    }

    private ChatRoomMember memberRowOf(Long chatRoomId, Long memberId) {
        return chatRoomMemberRepository.findByMemberId(memberId).stream()
                .filter(row -> row.getChatRoomId().equals(chatRoomId))
                .findFirst()
                .orElseThrow();
    }

    private Long 프로젝트_생성() {
        Project project = projectCreationService.createProject(
                new CreateProjectCommand(leaderId, "새코미", "설명", List.of()));
        return project.getId();
    }

    private Long chatRoomIdOf(Long projectId) {
        return chatRoomRepository.findByProjectId(projectId).orElseThrow().getId();
    }
}
