package simbiotics.library.links.triggers.actions;

import simbiotics.core.objects.PhysicalBond;
import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aBreakInteractions extends Action {


    public aBreakInteractions(){
        super("break_interactions");
    }

    @Override
    public void execute(){
        for(PhysicalBond bond : agent.getBody().getPhysicalBonds())
            if(!bond.getBondType().equals("internal_bond") && !bond.getBondType().equals("internal_branching_bond"))
                bond.destroy();
    }

    @Override
    public Action getCopy(){
        aBreakInteractions new_behaviour = new aBreakInteractions();
        new_behaviour.agent = agent;
        new_behaviour.action_id = action_id;
        return new_behaviour;
    }
}
