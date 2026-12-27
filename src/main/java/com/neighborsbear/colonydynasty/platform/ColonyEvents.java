package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.Views;
import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.workorders.WorkOrderType;
import com.minecolonies.api.eventbus.EventBus;
import com.minecolonies.api.eventbus.events.colony.ColonyCreatedModEvent;
import com.minecolonies.api.eventbus.events.colony.ColonyDeletedModEvent;
import com.minecolonies.api.eventbus.events.colony.buildings.BuildingConstructionModEvent;
import com.minecolonies.api.eventbus.events.colony.citizens.CitizenAddedModEvent;
import com.minecolonies.api.eventbus.events.colony.citizens.CitizenDiedModEvent;

/** MineColonies의 이벤트를 듣는다. */
final class ColonyEvents {
    private ColonyEvents() {
    }

    static void register() {
        EventBus bus = IMinecoloniesAPI.getInstance().getEventBus();
        bus.subscribe(CitizenDiedModEvent.class, event -> {
            if (event.getCitizen() instanceof ICitizenData citizen) {
                DynastyService.onDeath(citizen);
            }
        });
        bus.subscribe(CitizenAddedModEvent.class, event -> {
            if (event.getSource() == CitizenAddedModEvent.CitizenAddedSource.RESURRECTED && event.getCitizen() instanceof ICitizenData citizen) {
                DynastyService.onResurrected(citizen);
            }
        });
        bus.subscribe(BuildingConstructionModEvent.class, event -> {
            WorkOrderType type = event.getWorkOrder().getWorkOrderType();
            if (type == WorkOrderType.BUILD || type == WorkOrderType.UPGRADE) {
                DynastyService.onBuilt(event.getColony(), event.getWorkOrder().getTargetLevel());
            }
        });
        // 정착지를 처음 세우면 왕조를 열지 묻는다
        bus.subscribe(ColonyCreatedModEvent.class, event -> Views.askToFound(event.getColony()));
        bus.subscribe(ColonyDeletedModEvent.class, event -> DynastyService.onColonyDeleted(event.getColony()));
    }
}
