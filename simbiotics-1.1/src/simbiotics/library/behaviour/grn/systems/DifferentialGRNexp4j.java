package simbiotics.library.behaviour.grn.systems;

import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iHaveMechanism;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.library.structures.DifferentialEquation;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.odes.OdeSolver;
import simbiotics.utils.maths.odes.OdeSystem;
import simbiotics.utils.tools.Cloner;
import simbiotics.utils.resolvers.MechanismResolver;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.*;

/**
 * Created by jonny on 09/07/15.
 */
public class DifferentialGRNexp4j extends Behaviour implements OdeSystem, iHaveMechanism {

    /** Variables **/
    protected double[] y;
    protected ArrayList<String> species_ids;
    protected HashMap<String, Double> parameter_objects;
    public boolean use_extracellular_chemicals = true;
    public HashMap<String, DifferentialEquation> equations = new HashMap<>();
    public String species_list = "";
    public String parameters = "";

    private Expression e;

    /** DiffentialGRN Constructor(s) **/
    public DifferentialGRNexp4j(){
        setBehaviourType("differential_equations");
        MechanismResolver.add(this);

    }
    public DifferentialGRNexp4j(String behaviour_type){
        this();
        setBehaviourType(behaviour_type);
    }

    @Override
    public iBehaviour getCopy(){
        DifferentialGRNexp4j grn = new DifferentialGRNexp4j();
        grn.use_extracellular_chemicals = use_extracellular_chemicals;
        grn.species_list = species_list;
        grn.species_ids = species_ids;
        grn.parameters = parameters;

        for(Map.Entry<String, DifferentialEquation> equation : equations.entrySet())
            grn.equations.put(equation.getKey(), equation.getValue().getCopy());

        return Cloner.cloneBehaviour(grn, this);
    }
    public iBehaviour divide(double ratio){
        iBehaviour behaviour = getCopy();
        divideQuantities(ratio);
        return Cloner.cloneBehaviour((Behaviour) behaviour, this);
    }

    public void divideQuantities(double ratio){
        if(y.length > 0){
            for(int i = 0; i < y.length; i++){
                if(agent.getState(species_ids.get(i)).getStateType().equals("mass")){
                    y[i] = agent.getBody().getMass();
                    continue;
                }
                y[i] *= ratio;
            }
        }
    }

    @Override
    public void resolveMechanism(){
        resolveSpecies();
        resolveParameters();
    }

    public void resolveParameters(){
        if(parameters.equals(""))
            return;

        String[] tokens = parameters.split(",");

        parameter_objects = new HashMap<>();

        for(String parameter_expression : tokens){
            String[] parameter_tokens = parameter_expression.split("=");
            String parameter = parameter_tokens[0].replace(" ", "");
            Double value = Double.valueOf(parameter_tokens[1].replace(" ", ""));
            parameter_objects.put(parameter, value);
        }
    }

    public void resolveSpecies(){
        if(species_list.equals(""))
            return;

        String[] tokens = species_list.split(",");

        species_ids = new ArrayList<>();

        for(String variable : tokens)
            species_ids.add(variable.replace(" ", ""));
    }


    public ArrayList<iState> getInitialStates(){
        ArrayList<iState> initial = new ArrayList<>();
        for(String species_id : species_ids){
            initial.add(new Species(species_id));
        }
        return initial;
    }

    /** The equations **/
    public double[] derivativeSystem(double x, double[] y){
        double[] dy = new double[species_ids.size()];
        double dt = Constants.get("TIME_STEP");


        // SOLVE THE SYSTEM
        for(int i = 0; i < species_ids.size(); i++){
            DifferentialEquation eq = getEquationFor(species_ids.get(i));
            if(eq == null){
                System.out.println("DifferentGRNexp4j : Error! Could not find the equation for species ["+species_ids.get(i)+"]");
                System.err.println("DifferentGRNexp4j : Error! Could not find the equation for species ["+species_ids.get(i)+"]");
                continue;
            }
            Set<String> variables = eq.getVariables();
            if(variables == null)
                e = new ExpressionBuilder(eq.getEquation()).build();
            else
                e = new ExpressionBuilder(eq.getEquation()).variables(variables).build();

            if(variables != null){
                for(String a_variable : variables){
                    double value = getValueFrom(y, a_variable);
                    if(value == Double.MIN_VALUE)
                        value = getParameter(a_variable);
                    e.setVariable(a_variable, value);
                }
            }

            dy[i] = e.evaluate();
        }
        return dy;
    }

    private double getParameter(String parameter){
        return parameter_objects.get(parameter);
    }

    public DifferentialEquation getEquationFor(String species_id){
        for(DifferentialEquation eq : equations.values())
            if(eq.getId().equals(species_id))
                return eq;
        return null;
    }

    public double getValueFrom(double[] y, String target){
        for(int i = 0; i < species_ids.size(); i++)
            if(species_ids.get(i).equals(target))
                return y[i];
        return Double.MIN_VALUE;
    }

    /** Run the module at each iteration **/
    public void run(){
        y = OdeSolver.rungeKutta45(this, World.getInstance().getWorldTime(), updateSpecies(y), Constants.get("TIME_STEP"));
    }


    public void apply(){
        updateCell(y);
    }

    /** Store gene data in y array for integration **/
    public double[] updateSpecies(double[] y){

        for(int i = 0; i < species_ids.size(); i++){
            iState state = agent.getState(species_ids.get(i));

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
    public void updateCell(double[] y){
        for(int i = 0; i < species_ids.size(); i++){
            iState state = agent.getState(species_ids.get(i));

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
        resolveMechanism();
        ArrayList<iState> species = getInitialStates();

        cell.addStateIfNotThere(species, use_extracellular_chemicals ? "chemical" : "state");

        if(species_ids != null)
            if(species_ids.size() == 0)
                species_ids = new ArrayList<>();

        for(int i = 0; i < species.size(); i++)
            species_ids.add(species.get(i).getStateId());

        y = new double[species_ids.size()];

        installAllWorldSubstances();
    }

    public void installAllWorldSubstances(){
        for(Chemical chemical : World.getInstance().getChemicals())
            agent.getBody().addIntracellularChemical(chemical.getCopy());
    }

    /** Getters and setters **/
    public int getNumberOfSpecies() {
        return species_ids.size();
    }

    /** Serialization/deserialization (saving and loading) **/
    public void deserialize(DataInputStream is) throws IOException{

    }
    public void serialize(DataOutputStream os) throws IOException{

    }
}
