/** Purpose: BillGroup aggregate persistence port | Caller: Group/Expense/Payment/Settlement use cases | Deps: BillGroup | Public API: save, findById | Side Effects: None (interface). */
package com.allobank.splitbill.domain.port;

import com.allobank.splitbill.domain.model.BillGroup;
import java.util.Optional;
import java.util.UUID;

public interface BillGroupRepository {

    BillGroup save(BillGroup group);

    Optional<BillGroup> findById(UUID groupId);
}
