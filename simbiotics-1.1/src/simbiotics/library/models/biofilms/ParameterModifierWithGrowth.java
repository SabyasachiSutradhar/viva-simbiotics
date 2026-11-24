package simbiotics.library.models.biofilms;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;

/**
 * Created by jonny on 09/09/17.
 */
public class ParameterModifierWithGrowth extends BindStateToBehaviourActivity {

    private boolean active;

    public double active_adhesion = 100;
    public double inactive_adhesion = 0.001;
    public double active_random = 0.0;
    public double inactive_random = 2.2;

    public ParameterModifierWithGrowth(){
        super("parameter_modifier");
    }
    public ParameterModifierWithGrowth(String state_id, String behaviour_id){

        super("parameter_modifier");
        this.state_id = state_id;
        this.behaviour_id = behaviour_id;
    }


    public void update(){
        if(active == state.isActive())
            return;
        active = state.isActive();
        if(active){
            ((CellAdhesion)behaviour).local_factor = active_adhesion;
            ((ConstantGrowth)behaviour.getAgent().<ConstantGrowth>getCellModuleByKey("constant_growth")).growth_rate = 0.002;
            ((RandomWalk)behaviour.getAgent().getCellModuleCasted("random_walk")).setRandomConstant(active_random);
        }else{
            ((CellAdhesion)behaviour).local_factor = inactive_adhesion;
            ((ConstantGrowth)behaviour.getAgent().<ConstantGrowth>getCellModuleByKey("constant_growth")).growth_rate = 0.00005;
            ((RandomWalk)behaviour.getAgent().getCellModuleCasted("random_walk")).setRandomConstant(inactive_random);
        }
    }

    public void install(iAgent cell){
        super.install(cell);
        active = !state.isActive();
    }

    public ParameterModifierWithGrowth getCopy(){
        return new ParameterModifierWithGrowth(state_id, behaviour_id);
    }
}