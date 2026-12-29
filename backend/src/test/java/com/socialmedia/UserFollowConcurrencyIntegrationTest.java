package com.socialmedia;

import com.socialmedia.model.User;
import com.socialmedia.repository.UserRepository;
import com.socialmedia.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class UserFollowConcurrencyIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    private User target;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        target = userRepository.saveAndFlush(new User("target_user", "Target User", "target@example.com", "hashed-pw"));
    }

    @Test
    void concurrentDistinctFollowersDoNotLoseUpdates() throws Exception {
        int followerCount = 10;
        List<String> followerEmails = new ArrayList<>();
        for (int i = 0; i < followerCount; i++) {
            User u = userRepository.saveAndFlush(
                    new User("follower_" + i, "Follower " + i, "follower" + i + "@example.com", "hashed-pw")
            );
            followerEmails.add(u.getEmail());
        }

        ExecutorService pool = Executors.newFixedThreadPool(followerCount);
        CountDownLatch ready = new CountDownLatch(followerCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (String email : followerEmails) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                userService.followUser(email, target.getUsername());
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        User refreshedTarget = userRepository.findById(target.getId()).orElseThrow();
        long relationshipCount = userRepository.countFollowers(target.getId());
        assertThat(relationshipCount).isEqualTo(followerCount);
        assertThat(refreshedTarget.getFollowers()).isEqualTo(followerCount);
    }

    @Test
    void concurrentDuplicateFollowsCreateSingleRelationshipAndCount() throws Exception {
        User alice = userRepository.saveAndFlush(new User("alice_c", "Alice C", "alice.c@example.com", "hashed-pw"));
        int attempts = 8;

        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < attempts; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                userService.followUser(alice.getEmail(), target.getUsername());
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        User refreshedTarget = userRepository.findById(target.getId()).orElseThrow();
        User refreshedAlice = userRepository.findById(alice.getId()).orElseThrow();
        assertThat(userRepository.countFollowers(target.getId())).isEqualTo(1L);
        assertThat(refreshedTarget.getFollowers()).isEqualTo(1);
        assertThat(refreshedAlice.getFollowing()).containsExactly(target.getId());
    }

    @Test
    void concurrentMutualFollowDoesNotDeadlock() throws Exception {
        User alice = userRepository.saveAndFlush(new User("alice_m", "Alice M", "alice.m@example.com", "hashed-pw"));
        User bob = userRepository.saveAndFlush(new User("bob_m", "Bob M", "bob.m@example.com", "hashed-pw"));

        int rounds = 4;
        ExecutorService pool = Executors.newFixedThreadPool(rounds * 2);
        CountDownLatch ready = new CountDownLatch(rounds * 2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < rounds; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                userService.followUser(alice.getEmail(), bob.getUsername());
            }));
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                userService.followUser(bob.getEmail(), alice.getUsername());
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(userRepository.countFollowers(alice.getId())).isEqualTo(1L);
        assertThat(userRepository.countFollowers(bob.getId())).isEqualTo(1L);
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getFollowers()).isEqualTo(1);
        assertThat(userRepository.findById(bob.getId()).orElseThrow().getFollowers()).isEqualTo(1);
    }

    @Test
    void concurrentUnfollowKeepsCountConsistentAtZero() throws Exception {
        User alice = userRepository.saveAndFlush(new User("alice_u", "Alice U", "alice.u@example.com", "hashed-pw"));
        userService.followUser(alice.getEmail(), target.getUsername());
        assertThat(userRepository.findById(target.getId()).orElseThrow().getFollowers()).isEqualTo(1);

        int attempts = 6;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < attempts; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                userService.unfollowUser(alice.getEmail(), target.getUsername());
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(userRepository.countFollowers(target.getId())).isEqualTo(0L);
        assertThat(userRepository.findById(target.getId()).orElseThrow().getFollowers()).isEqualTo(0);
    }
}
