package com.team9.appointment.service;

import com.team9.appointment.entity.FavoriteProvider;
import com.team9.appointment.entity.Provider;
import com.team9.appointment.entity.User;
import com.team9.appointment.exception.ResourceNotFoundException;
import com.team9.appointment.repository.FavoriteProviderRepository;
import com.team9.appointment.repository.ProviderRepository;
import com.team9.appointment.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteService {

    private final FavoriteProviderRepository favoriteRepository;
    private final UserRepository userRepository;
    private final ProviderRepository providerRepository;

    public FavoriteService(
            FavoriteProviderRepository favoriteRepository,
            UserRepository userRepository,
            ProviderRepository providerRepository
    ) {
        this.favoriteRepository = favoriteRepository;
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
    }

    @Transactional(readOnly = true)
    public List<Long> getMyFavoriteProviderIds(Long customerId) {
        return favoriteRepository.findProviderIdsByCustomerId(customerId);
    }

    @Transactional
    public void addFavorite(Long customerId, Long providerId) {
        if (favoriteRepository.existsByCustomerIdAndProviderId(customerId, providerId)) {
            return;
        }
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Provider provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found"));

        FavoriteProvider fav = new FavoriteProvider();
        fav.setCustomer(customer);
        fav.setProvider(provider);
        favoriteRepository.save(fav);
    }

    @Transactional
    public void removeFavorite(Long customerId, Long providerId) {
        favoriteRepository.findByCustomerIdAndProviderId(customerId, providerId)
                .ifPresent(favoriteRepository::delete);
    }
}
