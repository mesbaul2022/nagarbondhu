package com.nagarbondhu.unit;

import com.nagarbondhu.dto.request.UpdateComplaintRequest;
import com.nagarbondhu.entity.Complaint;
import com.nagarbondhu.entity.Role;
import com.nagarbondhu.entity.User;
import com.nagarbondhu.entity.enums.ComplaintCategory;
import com.nagarbondhu.entity.enums.ComplaintPriority;
import com.nagarbondhu.entity.enums.ComplaintStatus;
import com.nagarbondhu.entity.enums.RoleName;
import com.nagarbondhu.exception.InvalidOperationException;
import com.nagarbondhu.exception.UnauthorizedAccessException;
import com.nagarbondhu.pattern.flyweight.CategoryMetadata;
import com.nagarbondhu.pattern.flyweight.CategoryMetadataFlyweightFactory;
import com.nagarbondhu.pattern.proxy.ComplaintAccessProxy;
import com.nagarbondhu.pattern.proxy.ComplaintOperations;
import com.nagarbondhu.pattern.singleton.TrackingIdGenerator;
import com.nagarbondhu.repository.ComplaintRepository;
import com.nagarbondhu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DesignPatternsUnitTest {

    @Mock
    private ComplaintOperations target;

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ComplaintAccessProxy complaintAccessProxy;

    @Test
    void singletonTrackingGenerator_returnsSameInstanceAndUniqueIds() {
        TrackingIdGenerator firstInstance = TrackingIdGenerator.getInstance();
        TrackingIdGenerator secondInstance = TrackingIdGenerator.getInstance();

        assertSame(firstInstance, secondInstance);

        Set<String> generatedIds = new HashSet<>();
        long previousSequence = -1L;

        for (int i = 0; i < 5; i++) {
            String trackingNo = firstInstance.nextTrackingNumber();
            assertNotNull(trackingNo);
            assertTrue(
                    trackingNo.matches("^NB-\\d{4}-\\d{5}$"),
                    "Expected NB-YYYY-NNNNN format but got: " + trackingNo);
            assertTrue(generatedIds.add(trackingNo), "Duplicate tracking number generated: " + trackingNo);

            long currentSequence = Long.parseLong(trackingNo.substring(trackingNo.lastIndexOf('-') + 1));
            if (previousSequence != -1L) {
                assertEquals(previousSequence + 1L, currentSequence);
            }
            previousSequence = currentSequence;
        }
        assertEquals(5, generatedIds.size());
    }

    @Test
    void flyweightFactory_cachesAndReusesCategoryMetadata() {
        CategoryMetadata firstFetch = CategoryMetadataFlyweightFactory.getMetadata(ComplaintCategory.WATERLOGGING);
        CategoryMetadata secondFetch = CategoryMetadataFlyweightFactory.getMetadata(ComplaintCategory.WATERLOGGING);

        assertNotNull(firstFetch);
        assertSame(firstFetch, secondFetch);
        assertEquals("Waterlogging", firstFetch.getDisplayName());
        assertEquals(ComplaintPriority.HIGH, firstFetch.getDefaultPriority());
        assertEquals(12, firstFetch.getSlaHours());
        assertEquals("#0d6efd", firstFetch.getBadgeColor());

        CategoryMetadata waterSupply = CategoryMetadataFlyweightFactory.getMetadata(ComplaintCategory.WATER_SUPPLY);
        assertNotSame(firstFetch, waterSupply);
        assertSame(waterSupply, CategoryMetadataFlyweightFactory.getMetadata(ComplaintCategory.WATER_SUPPLY));
    }

    @Test
    void proxy_blocksEditWhenComplaintIsInProgressOrNonOwner() {
        Role buyerRole = Role.builder().id(3L).name(RoleName.BUYER).build();

        User owner = User.builder()
                .id(10L)
                .name("Owner Resident")
                .email("owner@nagarbondhu.gov.bd")
                .roles(Set.of(buyerRole))
                .build();

        User otherResident = User.builder()
                .id(20L)
                .name("Other Resident")
                .email("other@nagarbondhu.gov.bd")
                .roles(Set.of(buyerRole))
                .build();

        Complaint inProgressComplaint = Complaint.builder()
                .id(50L)
                .trackingNo("NB-2026-00050")
                .title("Blocked Drainage")
                .status(ComplaintStatus.IN_PROGRESS)
                .reporter(owner)
                .build();

        UpdateComplaintRequest editRequest = UpdateComplaintRequest.builder()
                .title("Attempted Edit")
                .description("Attempted description change")
                .location("Mirpur 10")
                .build();

        when(complaintRepository.findById(50L)).thenReturn(Optional.of(inProgressComplaint));
        when(userRepository.findByEmail("owner@nagarbondhu.gov.bd")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmail("other@nagarbondhu.gov.bd")).thenReturn(Optional.of(otherResident));

        assertThrows(
                InvalidOperationException.class,
                () -> complaintAccessProxy.updateComplaint(50L, editRequest, "owner@nagarbondhu.gov.bd"));

        assertThrows(
                UnauthorizedAccessException.class,
                () -> complaintAccessProxy.updateComplaint(50L, editRequest, "other@nagarbondhu.gov.bd"));

        verify(target, never()).updateComplaint(any(), any(), any());
    }
}
