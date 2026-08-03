package com.ssafy.secome.project.application;

import com.ssafy.secome.chat.application.ChatRoomProvisioningService;
import com.ssafy.secome.project.application.CreateProjectCommand.InterviewAnswerCommand;
import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectInterviewAnswer;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectCreationService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectInterviewAnswerRepository projectInterviewAnswerRepository;
    private final ChatRoomProvisioningService chatRoomProvisioningService;

    @Transactional
    public Project createProject(CreateProjectCommand command) {
        Project project = projectRepository.save(
                Project.create(command.leaderId(), command.projectName(), command.description()));
        projectMemberRepository.save(ProjectMember.leader(project.getId(), command.leaderId()));

        List<InterviewAnswerCommand> answers = command.interviewAnswers();
        for (int i = 0; i < answers.size(); i++) {
            InterviewAnswerCommand answer = answers.get(i);
            projectInterviewAnswerRepository.save(
                    ProjectInterviewAnswer.create(project.getId(), answer.questionText(), answer.answerText(), i));
        }
        chatRoomProvisioningService.createFor(project.getId(), command.leaderId());
        return project;
    }
}
