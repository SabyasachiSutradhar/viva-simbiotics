import qEventManager
from qEventManager import *

from kivy.core.window import Window
from kivy.app import App

class qWizard(object):

	walkthroughs = {}
	
	def __init__(self):
		self.loadWalkthroughs()

	def runWalkthrough(self, walkthrough_id):
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		screen.ensureScreen()
		if walkthrough_id == "walkthrough1":
			screen.refresh()
		
		## get the walkthrough item and its root part
		walkthrough = self.getWalkthrough(walkthrough_id)	
		root = walkthrough.get("root")
		
		## create the event data to run the root part
		data = {}
		data["walkthrough"] = walkthrough
		data["mode"] = "walkthrough"
		data["to_show"] = walkthrough.get(root).get("this")
		## post the event to start the walkthrough

		qEventManager.postEvent(Event("do_the_walkthrough", "task", "show_dialog", data))
		
	
	def addPart(self, parts, part_id, part):
		
		## store the part id and the next part id in the top level of the part
		part["this"] = part_id
		part["next"] = "_".join(part_id.split("_")[:-1])+"_"+str(int(part_id.split("_")[-1])+1)
		
		## update the event to post to have the required info
		event_to_post = part.get("to_post")
		
		## if there are no parts defined yet, then set this part id as the root
		if len(parts) == 0:
			parts["root"] = part_id
			
		## add this part to the parts map (which is populated by 'part_id -> part'
		parts[part_id] = part
		return parts
				 	
	def loadWalkthroughs(self):
		width = Window.width
		height = Window.height
		
		## CREATE WALK THROUGH 0
		parts = {}
		parts = self.addPart(parts, "walk0_1", {"name":"explain_interface", "style":"image", "pos":(400, height/2), "width":"900", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(filebar)"})})
		parts = self.addPart(parts, "walk0_2", {"name":"explain_interface", "style":"image", "pos":(250, height-(height*0.4)), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(config_editor)"})})
		parts = self.addPart(parts, "walk0_3", {"name":"explain_interface", "style":"image", "pos":(150, height-(height*0.5)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(model_editor)"})})
		parts = self.addPart(parts, "walk0_4", {"name":"explain_interface", "style":"image", "pos":(650, height-(height*0.5)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(display_panel)"})})
		parts = self.addPart(parts, "walk0_5", {"name":"explain_interface", "style":"image", "pos":(1400, height-(height*0.6)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(button_panel)"})})
		parts = self.addPart(parts, "walk0_6", {"name":"explain_interface", "style":"image", "pos":(1750, 200), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(info_display)"})})
		parts = self.addPart(parts, "walk0_7", {"name":"explain_interface", "style":"image", "pos":(900, 50), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), show(control(yesno)), removehighlight()"})})
		parts = self.addPart(parts, "walk0_8", {"name":"explain_interface", "style":"image", "pos":(400, height-(height*0.5)), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"close_dialogs"})})
		parts["next_walkthrough"] = "walkthrough1"
		self.walkthroughs["walkthrough0"] = parts
		
		## CREATE WALK THROUGH 1
		parts = {}
		parts = self.addPart(parts, "walk1_1", {"name":"explain_interface", "style":"image", "pos":(400, height/2), "width":"900", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(filebar)"})})
		parts = self.addPart(parts, "walk1_2", {"name":"explain_interface", "style":"image", "pos":(250, height-(height*0.4)), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(config_editor)"})})
		parts = self.addPart(parts, "walk1_3", {"name":"explain_interface", "style":"image", "pos":(150, height-(height*0.5)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(model_editor)"})})
		parts = self.addPart(parts, "walk1_4", {"name":"explain_interface", "style":"image", "pos":(650, height-(height*0.5)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(display_panel)"})})
		parts = self.addPart(parts, "walk1_5", {"name":"explain_interface", "style":"image", "pos":(1400, height-(height*0.6)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(button_panel)"})})
		parts = self.addPart(parts, "walk1_6", {"name":"explain_interface", "style":"image", "pos":(1750, 200), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), highlight(info_display)"})})
		parts = self.addPart(parts, "walk1_7", {"name":"explain_interface", "style":"image", "pos":(900, 50), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"show(dialog(next)), show(control(yesno)), removehighlight()"})})
		parts = self.addPart(parts, "walk1_8", {"name":"explain_interface", "style":"image", "pos":(400, height-(height*0.5)), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"close_dialogs"})})
		parts["next_walkthrough"] = "walkthrough2"
		self.walkthroughs["walkthrough1"] = parts
		
		## CREATE WALK THROUGH 2
		parts2 = {}
		parts2 = self.addPart(parts2, "walk2_1", {"name":"explain_interface", "style":"image", "pos":(90, height-(height*0.25)), "width":"550", "height":"250", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"created(model)", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_2", {"name":"explain_interface", "style":"image", "pos":(900, height-(height*0.5)), "width":"800", "height":"800", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"added(world)", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_3", {"name":"explain_interface", "style":"image", "pos":(1800, 250), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"run(normal)", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_4", {"name":"explain_interface", "style":"image", "pos":(1800, 250), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"stop()", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_5", {"name":"explain_interface", "style":"image", "pos":(900, height-850), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"added(species)", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_6", {"name":"explain_interface", "style":"image", "pos":(900, height-900), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"added(morphologies)", "actions":"show(dialog(next))"})})
		parts2 = self.addPart(parts2, "walk2_7", {"name":"explain_interface", "style":"image", "pos":(900, height-1050), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"added(initial_conditions)", "actions":"show(dialog(next)), show(control(yesno))"})})
		parts2 = self.addPart(parts2, "walk2_8", {"name":"explain_interface", "style":"image", "pos":(900, height-1050), "width":"600", "height":"600", "to_post": Event("my_event", 'trigger', 'wait_for_event', {"conditions":"pressed(continue)", "actions":"close_dialogs"})})
		parts2["next_walkthrough"] = "walkthrough3"
		self.walkthroughs["walkthrough2"] = parts2
		
		
	def getWalkthrough(self, walkthrough_id):
		return self.walkthroughs.get(walkthrough_id)
	
	
