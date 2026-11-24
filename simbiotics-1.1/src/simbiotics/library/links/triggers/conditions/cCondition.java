package simbiotics.library.links.triggers.conditions;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.base.TriggerManager;

/**
 * Created by jonny on 30/01/18.
 */
public class cCondition extends Condition {

    public String lhs = "";
    public String relation = "";
    public String rhs = "";

    private String lhs_type = "STATE";
    private String rhs_type = "STATE";

    public cCondition(){
        super("general_condition");
    }
    public cCondition(String lhs, String relation, String rhs){
        this();
        this.lhs = lhs;
        this.relation = relation;
        this.rhs = rhs;
    }

    public void parseCondition(){
        if(lhs != null)
            lhs = lhs.replace(" ", "");
        if(relation != null)
            relation = relation.replace(" ", "");

        if(rhs != null)
            rhs = rhs.replace(" ", "");

        if(TriggerManager.isStaticProperty(lhs))
            lhs_type = "PROPERTY";
        else if(TriggerManager.isNumeric(lhs))
            lhs_type = "VALUE";
        else if(TriggerManager.isBoolean(lhs))
            lhs_type = "BOOLEAN";
        else if(lhs.contains("intra_")){
            lhs_type = "INTRA";
            this.lhs = lhs.replace("intra_", "");
        }
        else if(lhs.contains("extra_")){
            lhs_type = "EXTRA";
            this.lhs = lhs.replace("extra_", "");
        }


        if(TriggerManager.isStaticProperty(rhs))
            rhs_type = "PROPERTY";
        else if(TriggerManager.isNumeric(rhs))
            rhs_type = "VALUE";
        else if(TriggerManager.isBoolean(rhs))
            rhs_type = "BOOLEAN";
        else if(rhs.contains("intra_")){
            rhs_type = "INTRA";
            this.rhs = rhs.replace("intra_", "");
        }
        else if(rhs.contains("extra_")){
            rhs_type = "EXTRA";
            this.rhs = rhs.replace("extra_", "");
        }
    }


    @Override
    public boolean isTrue(){

        // GET VALUE OBJECT
        Object lhs_value = null;
        Object rhs_value = null;

        if(lhs_type.equals("STATE"))
            lhs_value = agent.getState(lhs).getValue();
        else if(lhs_type.equals("PROPERTY"))
            lhs_value = TriggerManager.getPropertyFromAgent(lhs, agent);
        else if(lhs_type.equals("INTRA"))
            lhs_value = agent.getBody().getIntracellularChemicals().get(lhs).getQuantity();
        else if(lhs_type.equals("EXTRA"))
            lhs_value = agent.getBody().getExtracellularChemicals().get(lhs).getQuantity();
        else
            lhs_value = lhs;

        if(rhs_type.equals("STATE"))
            rhs_value = agent.getState(rhs).getValue();
        else if(rhs_type.equals("PROPERTY"))
            rhs_value = TriggerManager.getPropertyFromAgent(rhs, agent);
        else if(rhs_type.equals("INTRA"))
            rhs_value = agent.getBody().getIntracellularChemicals().get(rhs).getQuantity();
        else if(rhs_type.equals("EXTRA"))
            rhs_value = agent.getBody().getExtracellularChemicals().get(rhs).getQuantity();
        else
            rhs_value = rhs;

        // BOOLEANS
        if(lhs_type.equals("BOOLEAN") || rhs_type.equals("BOOLEAN")){
            if(rhs_type.equals("BOOLEAN"))
                if(lhs_type.equals("STATE"))
                    lhs_value = agent.getState(lhs).isActive();

            if(lhs_type.equals("BOOLEAN"))
                if(rhs_type.equals("STATE"))
                    rhs_value = agent.getState(rhs).isActive();

            boolean l = Boolean.valueOf(String.valueOf(lhs_value));
            boolean r = Boolean.valueOf(String.valueOf(rhs_value));

            if(relation.equals("=="))
                return l == r;
            else if(relation.equals("!="))
                return l != r;
        }

        // STATES AND VALUES
        double l = Double.valueOf(String.valueOf(lhs_value));
        double r = Double.valueOf(String.valueOf(rhs_value));

        if(relation.equals("=="))
            return l == r;
        else if(relation.equals("!="))
            return l != r;
        else if(relation.equals(">"))
            return l > r;
        else if(relation.equals(">="))
            return l >= r;
        else if(relation.equals("<"))
            return l < r;
        else if(relation.equals("<="))
            return l <= r;

        return false;
    }

    public void setAgent(iAgent agent){
        super.setAgent(agent);
        parseCondition();
    }

    @Override
    public Condition getCopy(){
        cCondition condition = new cCondition();
        condition.lhs = lhs;
        condition.rhs = rhs;
        condition.lhs_type = lhs_type;
        condition.rhs_type = rhs_type;
        condition.relation = relation;
        condition.agent = agent;
        return condition;
    }
}
