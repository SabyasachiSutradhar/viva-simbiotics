package simbiotics.library.behaviour.grn.systems;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.odes.OdeSolver;
import simbiotics.utils.maths.odes.OdeSystem;
import simbiotics.utils.tools.Cloner;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 09/07/15.
 */
public class DifferentialGRNSimple extends Behaviour implements OdeSystem {

    /** Variables **/
    protected double[] y;
    protected String[] species_ids;
    public boolean use_extracellular_chemicals = true;

    /** DiffentialGRN Constructor(s) **/
    public DifferentialGRNSimple(){
        setBehaviourType("ode_grn");
    }
    public DifferentialGRNSimple(String behaviour_type){
        setBehaviourType(behaviour_type);
    }

    public ArrayList<iState> getInitialStates(){
        return new ArrayList<>();
    }

    /** The equations **/
    public double[] derivativeSystem(double x, double[] y){
        return new double[3];
    }

    /** Run the module at each iteration **/
    public void run(){
        y = OdeSolver.rungeKutta45(this, World.getInstance().getWorldTime(), updateSpecies(y, agent.getStates().getStatesAsArrayList()), Constants.get("TIME_STEP"));
    }

    @Override
    public iBehaviour getCopy(){
        DifferentialGRNSimple grn = new DifferentialGRNSimple();
        grn.use_extracellular_chemicals = use_extracellular_chemicals;
        return Cloner.cloneBehaviour(grn, this);
    }

    public void divideQuantities(double ratio){
        if(y.length > 0){
            for(int i = 0; i < y.length; i++){
                if(agent.getState(species_ids[i]).getStateType().equals("mass")){
                    y[i] = agent.getBody().getMass();
                    continue;
                }
                y[i] *= ratio;
            }
        }
    }
    public iBehaviour divide(double ratio){
        iBehaviour behaviour = getCopy();
        divideQuantities(ratio);
        return Cloner.cloneBehaviour((Behaviour) behaviour, this);
    }

    public void apply(){
        updateCell(y, agent.getStates().getStatesAsArrayList());
    }

    /** Store gene data in y array for integration **/
    public double[] updateSpecies(double[] y, ArrayList<iState> states){

        for(int i = 0; i < species_ids.length; i++){
            iState state = agent.getState(species_ids[i]);

            // if it's a chemical species, ensure it is synchronised with the intracellular quantity
            if(state.getStateType().equals("chemical")){
                y[i] = agent.getBody().getIntracellularChemicals().get(state.getStateId()).getQuantity();
                state.setValue(y[i]);
            }else{
                y[i] = (double)state.getValue();
            }
        }
        return y;
    }

    /** Update the genes **/
    public void updateCell(double[] y, ArrayList<iState> states){
        for(int i = 0; i < species_ids.length; i++){
            iState state = agent.getState(species_ids[i]);

            // if the chemical species, make sure to add the difference (y[i] - state.getData() [this is equal to new value - old value])
            // then add this difference (which is the amount which has been produced or consumed in the solver) to the intracellular quantity
            if(state.getStateType().equals("chemical")){
                double difference = y[i] - (double) state.getValue();
                agent.getBody().getIntracellularChemicals().get(state.getStateId()).addQuantity(difference);
                state.setValue(agent.getBody().getIntracellularChemicals().get(state.getStateId()).getQuantity());
                state.update();
            }else{
                state.setValue(y[i]);
            }
        }
    }

    /** Set the cell this module is associated with **/
    public void setAgent(iAgent cell){
        super.setAgent(cell);
        ArrayList<iState> species = getInitialStates();

        cell.addStateIfNotThere(species, use_extracellular_chemicals ? "chemical" : "state");

        species_ids = new String[species.size()];
        y = new double[species.size()];

        for(int i = 0; i < species.size(); i++)
            species_ids[i] = species.get(i).getStateId();

        installAllWorldSubstances();
    }

    public void installAllWorldSubstances(){
        for(Chemical chemical : World.getInstance().getChemicals())
            agent.getBody().addIntracellularChemical(chemical.getCopy());
    }

    /** Getters and setters **/
    public int getNumberOfSpecies() {
        return species_ids.length;
    }

    /** Serialization/deserialization (saving and loading) **/
    public void deserialize(DataInputStream is) throws IOException{

    }
    public void serialize(DataOutputStream os) throws IOException{

    }
}
