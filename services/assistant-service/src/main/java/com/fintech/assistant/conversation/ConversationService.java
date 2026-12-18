package com.fintech.assistant.conversation;

import com.fintech.assistant.access.TokenExchange;
import com.fintech.assistant.common.DomainException;
import com.fintech.assistant.conversation.QuestionLog.Started;
import com.fintech.assistant.model.AssistantModel;
import com.fintech.assistant.model.AssistantModel.Turn;
import com.fintech.assistant.model.AssistantUnavailableException;
import com.fintech.assistant.privacy.Aliases;
import com.fintech.assistant.privacy.PersonalData;
import com.fintech.assistant.tools.ClientTools;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
class ConversationService {

    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);

    private final QuestionLog questions;
    private final AssistantModel model;
    private final Instructions instructions;
    private final ClientTools tools;
    private final TokenExchange tokens;
    private final ConversationProperties properties;
    private final MeterRegistry meters;

    ConversationService(QuestionLog questions, AssistantModel model, Instructions instructions, ClientTools tools,
            TokenExchange tokens, ConversationProperties properties, MeterRegistry meters) {
        this.questions = questions;
        this.model = model;
        this.instructions = instructions;
        this.tools = tools;
        this.tokens = tokens;
        this.properties = properties;
        this.meters = meters;
    }

    AssistantStatus status(String userId) {
        return new AssistantStatus(model.isEnabled(), questions.questionsLeft(userId));
    }

    Conversation conversation(String userId, UUID before, int limit) {
        List<Question> page = questions.page(userId, before, limit);
        return new Conversation(page.stream().map(Question::revealed).toList(),
                page.size() < limit ? null : page.getLast().id());
    }

    void forget(String userId) {
        questions.forget(userId);
    }

    AnsweredQuestion ask(Jwt user, String idempotencyKey, AskRequest request) {
        String question = request.text().strip();
        Optional<Question> answered = questions.answered(user.getSubject(), idempotencyKey);
        if (answered.isPresent()) {
            return repeated(answered.get().revealed(), question);
        }
        requireEnabledModel();
        Aliases aliases = new Aliases();
        List<Turn> history = history(user.getSubject(), aliases);
        String text = PersonalData.mask(question, aliases);
        Started started = questions.start(user.getSubject(), idempotencyKey, text, aliases);
        Timer.Sample timer = Timer.start(meters);
        String outcome = "ERROR";
        try {
            String answer = answer(user, request, history, text, aliases);
            outcome = "ANSWERED";
            return questions.finish(started, text, answer, aliases).revealed();
        } catch (DomainException e) {
            outcome = e.code().name();
            questions.fail(started);
            throw e;
        } catch (RuntimeException e) {
            log.error("Question {} failed: {}", started.claim().id(), e.getClass().getName());
            questions.fail(started);
            throw new AssistantUnavailableException("The question was not answered");
        } finally {
            timer.stop(meters.timer("assistant.questions", "outcome", outcome));
        }
    }

    private static AnsweredQuestion repeated(AnsweredQuestion answered, String question) {
        if (!answered.text().equals(question)) {
            throw new KeyReusedException();
        }
        return answered;
    }

    private void requireEnabledModel() {
        if (!model.isEnabled()) {
            throw new AssistantDisabledException();
        }
    }

    private String answer(Jwt user, AskRequest request, List<Turn> history, String text, Aliases aliases) {
        return model.answer(instructions.in(request.language()), history, text,
                tools.of(tokens.onBehalfOf(user), aliases));
    }

    private List<Turn> history(String userId, Aliases aliases) {
        return questions.page(userId, null, properties.remembered()).reversed().stream()
                .map(question -> new Turn(aliases.adopt(question.text(), question.aliases()),
                        aliases.adopt(question.answer(), question.aliases())))
                .toList();
    }
}
