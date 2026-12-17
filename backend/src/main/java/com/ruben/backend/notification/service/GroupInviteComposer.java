package com.ruben.backend.notification.service;

import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.trip.dto.GroupInvite;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Writes the private message with the Telegram group of a trip (A5): the trip name, the group
 * invite link and `{publicUrl}/trips/{tripId}`. The Spanish text is in the resource
 * `telegram/group-invite.txt`, with the placeholders `{tripName}`, `{inviteLink}` and `{tripLink}`.
 * It is plain text, sent without a parse mode, so a name is shown as it was typed.
 */
@Component
public class GroupInviteComposer {

  private static final String TEMPLATE_RESOURCE = "telegram/group-invite.txt";

  private final String template;
  private final String publicUrl;

  @Autowired
  public GroupInviteComposer(MailProperties properties) {
    this(properties, TextTemplates.read(TEMPLATE_RESOURCE));
  }

  GroupInviteComposer(MailProperties properties, String template) {
    this.template = template.replace("\r\n", "\n").strip();
    this.publicUrl = TextTemplates.withoutTrailingSlashes(properties.publicUrl().strip());
  }

  public String compose(Long tripId, GroupInvite invite) {
    return TextTemplates.fill(
        template,
        Map.of(
            "tripName", TextTemplates.plain(invite.tripName()),
            "inviteLink", invite.inviteLink(),
            "tripLink", publicUrl + "/trips/" + tripId));
  }
}
