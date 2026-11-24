package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iLink;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

/**
 * Created by jonny on 14/11/17.
 */
public abstract class Link<tA, tB> implements iLink<tA, tB> {
    @DomainBinding(target="links")
    public String link_id = "";

    @TypeBinding(type="links")
    public String link_type = "";

    public Link(){}
    public Link(String link_type){
        this.link_type = link_type;
        this.link_id = link_type;
    }

    public String getLinkId(){
        return link_id;
    }

    public void setLinkId(String link_id){
        this.link_id = link_id;
    }

    public String getLinkType(){
        return link_type;
    }
}
