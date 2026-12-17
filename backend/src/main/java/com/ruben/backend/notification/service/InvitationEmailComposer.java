package com.ruben.backend.notification.service;

import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.notification.event.InvitationCreatedEvent;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Writes the invitation email: who invites, which trip and the link to answer it, `{publicUrl}
 * /invitations/{token}`. The Spanish text is in the resource `mail/invitation.txt`: its first line
 * is the subject and the rest the body, with the placeholders `{inviterName}`, `{tripName}` and
 * `{link}`. It only builds text, so it is tested without any mail server.
 */
@Component
public class InvitationEmailComposer {

  private static final String TEMPLATE = "mail/invitation.txt";

  private final String subjectTemplate;
  private final String bodyTemplate;
  private final String publicUrl;

  @Autowired
  public InvitationEmailComposer(MailProperties properties) {
    this(properties, TextTemplates.read(TEMPLATE));
  }

  InvitationEmailComposer(MailProperties properties, String template) {
    String text = template.replace("\r\n", "\n");
    int lineEnd = text.indexOf('\n');
    if (lineEnd < 0) {
      throw new IllegalArgumentException("The template needs a subject line and a body");
    }
    this.subjectTemplate = text.substring(0, lineEnd).strip();
    this.bodyTemplate = text.substring(lineEnd + 1).strip();
    this.publicUrl = TextTemplates.withoutTrailingSlashes(properties.publicUrl().strip());
  }

  public EmailContent compose(InvitationCreatedEvent event) {
    Map<String, String> values =
        Map.of(
            "inviterName", TextTemplates.plain(event.inviterName()),
            "tripName", TextTemplates.plain(event.tripName()),
            "link", publicUrl + "/invitations/" + event.token());
    return new EmailContent(
        event.invitedEmail(),
        TextTemplates.fill(subjectTemplate, values),
        TextTemplates.fill(bodyTemplate, values));
  }
}
