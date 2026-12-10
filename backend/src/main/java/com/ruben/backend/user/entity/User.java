package com.ruben.backend.user.entity;

import com.ruben.backend.image.entity.Image;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Entity
@Table(name = "users")
public class User {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;

  @Column(unique = true, nullable = false)
  private String email;

  @Column(nullable = false)
  private String password;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Role role;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private UserStatus status;

  private LocalDate registrationDate;

  /** Lazy, so loading a user never loads the bytes of the picture. */
  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "avatar_id", unique = true)
  private Image avatar;

  /** Null until the user connects Telegram. */
  @Column(unique = true)
  private Long telegramUserId;

  /** The one-time code of a pending connection, cleared once used. */
  @Column(unique = true, length = 64)
  private String telegramLinkToken;

  private Instant telegramLinkExpiresAt;

  protected User() {}

  public User(String name, String email, String password, Role role) {
    this.name = name;
    this.email = email;
    this.password = password;
    this.role = role;
    this.status = UserStatus.ACTIVE;
    this.registrationDate = LocalDate.now(ZoneId.systemDefault());
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public Role getRole() {
    return role;
  }

  public void setRole(Role role) {
    this.role = role;
  }

  public UserStatus getStatus() {
    return status;
  }

  public void setStatus(UserStatus status) {
    this.status = status;
  }

  public LocalDate getRegistrationDate() {
    return registrationDate;
  }

  public Image getAvatar() {
    return avatar;
  }

  public void setAvatar(Image avatar) {
    this.avatar = avatar;
  }

  public Long getTelegramUserId() {
    return telegramUserId;
  }

  public void setTelegramUserId(Long telegramUserId) {
    this.telegramUserId = telegramUserId;
  }

  public String getTelegramLinkToken() {
    return telegramLinkToken;
  }

  public void setTelegramLinkToken(String telegramLinkToken) {
    this.telegramLinkToken = telegramLinkToken;
  }

  public Instant getTelegramLinkExpiresAt() {
    return telegramLinkExpiresAt;
  }

  public void setTelegramLinkExpiresAt(Instant telegramLinkExpiresAt) {
    this.telegramLinkExpiresAt = telegramLinkExpiresAt;
  }
}
