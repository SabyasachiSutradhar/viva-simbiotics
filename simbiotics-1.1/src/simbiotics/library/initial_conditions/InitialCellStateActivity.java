package simbiotics.library.initial_conditions;

import simbiotics.plugs.base.State;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialCellStateActivity extends InitialCondition {

    public String species_id = "";
    public String state_id = "";
    public boolean value = true;

    public InitialCellStateActivity(){
        super("initial_cell_state_activity");
    }
    public InitialCellStateActivity(String species_id, String state_id, boolean value){
        this();
        this.species_id = species_id;
        this.state_id = state_id;
        this.value = value;
    }

    @Override
    public void run(World world){
        for(iAgent cell : World.getInstance().getCellList()){
            if(cell.getAgentType().equals(species_id)){
                if(cell.getState(state_id) == null)
                    cell.getStates().add(new State(state_id, "state"));

                iState state = cell.getState(state_id);
                state.setActive(value);
                state.update();
            }
        }
    }

    @Override
    public iInitialCondition getCopy(){
        InitialCellStateActivity initial = new InitialCellStateActivity(species_id, state_id, value);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.on = on;
        return initial;
    }
}
