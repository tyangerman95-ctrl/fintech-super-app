package com.fintech.bank.client;

import com.fintech.bank.common.Audit;
import com.fintech.bank.common.Ids;
import com.fintech.bank.common.Timestamps;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private final ClientRepository clients;

    ClientService(ClientRepository clients) {
        this.clients = clients;
    }

    @Transactional
    public ClientResponse onboard(String userId, OnboardClientRequest request, Audit audit) {
        if (clients.findByUserId(userId).isPresent()) {
            throw new ClientAlreadyOnboardedException();
        }
        if (clients.findByPhone(request.phone()).isPresent()) {
            throw new PhoneAlreadyRegisteredException();
        }
        Client client = new Client(Ids.newId(), userId, request.phone(), request.firstName().strip(),
                request.lastName().strip(), Timestamps.now());
        if (!clients.insert(client, audit)) {
            throw new PhoneAlreadyRegisteredException();
        }
        return ClientResponse.from(client);
    }

    @Transactional(readOnly = true)
    public ClientResponse current(String userId) {
        return ClientResponse.from(require(userId));
    }

    @Transactional(readOnly = true)
    public Client require(String userId) {
        return clients.findByUserId(userId).orElseThrow(OnboardingRequiredException::new);
    }
}
