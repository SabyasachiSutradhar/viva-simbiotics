import threading
import time
import sys
from kivy.app import App
import copy
from kivy.uix.image import Image
from kivy.clock import Clock, mainthread


from qWidgets import *

class EventManagerThread(object):
    def __init__(self, interval=0.25):
        self.interval = interval

        thread = threading.Thread(target=self.run, args=())
        thread.daemon = True           
        thread.start()    

    def run(self):
        while True:
			postman()
			time.sleep(self.interval)
			sys.stdout.flush()


class Event(object):
	def __init__(self, name, type, cmd, data):
		self.name = name
		self.type = type
		self.cmd = cmd
		self.data = data
		
event_to_process = None
events_to_remove = []
events = {}
my_counter = 0
max_counter = 50


def createEventThread():
	global event_thread
	event_thread = EventManagerThread()
	
def tickCounter():
	global my_counter
	my_counter = my_counter+1
	
def checkResetCounter():
	global my_counter
	global max_counter
	if my_counter > max_counter:
		my_counter = 0
		
def generateUniqueName(event):
	global events
	global my_counter
	unique_name = event.name
	if not events:
		return unique_name
	if unique_name in events:
		unique_name += str(my_counter)
		tickCounter()
	checkResetCounter()
	return unique_name


def postEvent(event):
	global events
	if not events:
		events = {}
	unique_name = generateUniqueName(event)
	event.name = unique_name
	events[unique_name] = event	
	
def removekey(d, key):
    if not d:
		return d
    if key not in d:
		return
    r = dict(d)
    del r[key]
    return r
    	
def cleanUpPost():
	global events_to_remove
	global events
	for event_name in events_to_remove:
		events = removekey(events, event_name)
	events_to_remove = []
		
	
def deliverPost():
	global events
	global event_type_functions
	global event_to_process
	if not events:
		events = {}
		return
	for event in events.values():
		event_to_process = event
		function = event_type_functions.get(event.type)
		if function:
			if function():
				removeEvent(event)
				continue
				
		data = event.data
		event_life_span = data.get("life_span")
		if not event_life_span:
			continue
		age = data.get("age")
		if not age:
			age = 0
			data["age"] = age
		if age >= event_life_span:
			removeEvent(event)
		data["age"] = age + 1
			
			
			
			
			
				
def postman():
	cleanUpPost()
	deliverPost()

def removeEvent(event):
	global events_to_remove
	events_to_remove.append(event.name)
	
def processTask():
	app = App.get_running_app()
	screen = app.root.get_screen("model_edit")
	
	global event_to_process
	event = event_to_process
	
	if not event:
		return True
	
	print event	
	cmd = event.cmd
	menus = ["new_menu", "load_menu", "edit_menu"]
	if cmd in menus:
		screen.open_popup(cmd)
		return True
	if cmd == "refresh_properties":
		qUtility.getModelEditorScreen().display_manager.updatePropertyWindow()
		return True
	if cmd == "type_error":
		screen.addError(cmd, event.data.get("location"))
		return True
	if cmd == "remove_highlight":
		screen.display_manager.removeHighlight()
		return True
	if cmd == "highlight":
		screen.display_manager.highlightInterface(event.data.get('task'))
		return True
	if cmd == "focus_property_value":
		screen.display_manager.focusPropertyValue()
		return True
	if cmd == "focus_binding_library":
		screen.display_manager.focusBindingLibrary()
		return True
	if cmd == "focus_bindings":
		screen.display_manager.focusBindings()
		return True
	if cmd == "focus_textinput":
		screen.display_manager.focusTextInput()
		return True
	if cmd == "pageup" or cmd == "pagedown":
		screen.display_manager.scrollDisplay(cmd)
		return True
	if cmd == "show_dialog":
		showDialog(event)
		#return True
	if cmd == "close_dialogs":
		clearDialogs()
		#return True
	if cmd == "up" or cmd == "down":
		screen.navigateWithArrows(cmd)
		return True
	if cmd == "left":
		screen.closeNode(cmd)
		return True
	if cmd == "right":
		screen.openNode(cmd)
		return True
	if cmd == "enter":
		cmd_data = event.data.get('task')
		if not cmd_data:
			screen.search_manager.selectSearchItem()
			return True
		screen.navigateWithEnter(cmd, cmd_data)
		return True
	return False
				
def showDialog(event):
	global dialog_mode_functions
	data = event.data
	mode = data.get("mode")
	if not mode:
		return
	function = dialog_mode_functions.get(mode)
	if function:
		function(event)
	

	
def processNotification():
	return False
	
def processTrigger():
	global event_to_process
	event = event_to_process
	
	if not event:
		return True
		
	if checkConditions(event):
		executeActions(event)
		return True
	return False
		

def checkConditions(event):
	global events
	conditions = event.data.get('conditions')
	condition_items = conditions.split("(")
	root = condition_items[0]
	target = condition_items[1].replace(")","")
	
	if root == "time_passed":
		time_in_millis = int(round(time.time() * 1000))
		if time_in_millis > float(event.data.get('birth_time')) + float(target):
			return True
	
	for name, event in events.iteritems():
		if root == "show_module" and event.cmd == "show_module":
			removeEvent(event)
			return True
		if root == "stop" and event.cmd == "stop":
			removeEvent(event)
			return True
		if root == "run" and event.cmd == "run":
			if event.data.get("run_type") == target:
				removeEvent(event)
				return True
		if root == "created" and event.cmd == "created":
			if event.data.get("item_type") == target:
				removeEvent(event)
				return True
		if root == "added" and event.cmd == "added":
			if event.data.get("parent_id") == target:
				removeEvent(event)
				return True
		if root == "pressed" and event.cmd == "pressed":
			if event.data.get("button") == target:
				removeEvent(event)
				return True
	return False
	
def executeActions(event):
	data = event.data
	actions = data.get('actions')
	all_actions = actions.split(",")
	for action in all_actions:
		action_items = action.split("(")
		
		if "show" in action_items[0]:	
			if "dialog" in action_items[1]:
				walkthrough = data.get("walkthrough")
				to_show = data.get("to_show")
				to_post = walkthrough.get(to_show).get("to_post")
				if to_post:
					to_post.data["walkthrough"] = walkthrough
					to_post.data["mode"] = "walkthrough"
					to_post.data["to_show"] = walkthrough.get(to_show).get("next")
					postEvent(to_post)
				createDialog(event)
			if "control" in action_items[1]:
				createControl(event, action_items[2].replace(")",""))
		
		if "removehighlight" in action_items[0]:
			postEvent(Event("remove_highlight", 'task', "remove_highlight", {}))
			return
			
		if "highlight" in action_items[0]:	
			postEvent(Event("do_highlight", 'task', "highlight", {'task': action_items[1].replace(")","")}))
		
		if "focus" in action_items[0]:
			if "text_input" in action_items[1]:	
				event.data.get("payload").focus = True
				event.data.get("payload").addText(qUtility.getModelEditorScreen().keyboard_manager.buffer)
				
		if action_items[0] == "close_dialogs":
			clearDialogs()	
	
def processWalkthrough(event):
	data = event.data
	walkthrough = data.get("walkthrough")
	to_show = data.get("to_show")
	
	for part, dialog in walkthrough.iteritems():
		if part == to_show:
			name = generateUniqueName(event)
			
			this = walkthrough.get(part)
			new_event = this.get("to_post")
			new_event.data["walkthrough"] = walkthrough
			new_event.data["mode"] = "walkthrough"
			new_event.data["to_show"] = walkthrough.get(part).get("next")
			new_event.data["life_span"] = 100000000000
			
			print "Showing part: " + str() + "\nNext part: " +  str(walkthrough.get(part).get("next"))
			postEvent(new_event)
			createDialog(event)
			removeEvent(event)

def createControl(event, type):
	print "CREATING CONTROL IF TYPE: " + str(type)
	app = App.get_running_app()
	screen = app.root.get_screen("model_edit")
	if type == "yesno":
		walkthrough = event.data.get('walkthrough').get('next_walkthrough')
		yesno = DraggableControl()
		yesno.cols = 1
		yesno.add_widget(TransparentLabel(size_hint_y=0.2))
		
		inner_grid = GridLayout()
		inner_grid.cols = 4
		inner_grid.add_widget(TransparentLabel(size_hint_y=0.2, size_hint_x=0.1))
		
		inner_grid.add_widget(Button(text="Continue editing", size_hint_x=None, width=200, size_hint_y=0.2, on_press=lambda a: screen.closeDialog(yesno)))
		inner_grid.add_widget(Button(text=walkthrough, size_hint_x=None, width=200, size_hint_y=0.2,  height=100, on_press=lambda a: nextWalkthrough(event, type, walkthrough, yesno)))
		
		
		inner_grid.add_widget(TransparentLabel(size_hint_y=0.2, size_hint_x=0.1))
		yesno.add_widget(inner_grid)

		yesno.add_widget(TransparentLabel(size_hint_y=0.2))
		yesno.size_hint = (0.25, 0.15)
		yesno.pos_hint_x = None
		yesno.pos_hint_y = None
		yesno.pos = ((screen.width/2)-(yesno.width/4), (screen.height/2))
		screen.add_widget(yesno)
		
def	nextWalkthrough(event, type, walkthrough_id, dialog):
	app = App.get_running_app()
	screen = app.root.get_screen("model_edit")
	screen.pressedEscape()
	screen.closeDialog(dialog)
	screen.wizard.runWalkthrough(walkthrough_id)
		
children = []
@mainthread
def createDialog(event):
	print "\n\nPROCESISNG: " + event.name + "\t"+event.data.get("to_show")
	app = App.get_running_app()
	screen = app.root.get_screen("model_edit")
	
	## loop through all child dialogs, get their position, width and height, and remove them
	global children
	child_pos, width, height = None, None, None
	for child in children:
		child_pos = copy.deepcopy(child.pos)
		width = copy.deepcopy(child.width)
		height = copy.deepcopy(child.height)
		screen.remove_widget(child)
	children = []
	
	## set the default x and y positions for dialog to be the center of the screen
	pos_x = screen.width / 2
	pos_y = screen.height / 2
	
	## if there was a chil,d set the x and y positions to be its current location
	if child_pos:
		pos_x = child_pos[0] + (width/2)
		pos_y = child_pos[1] + (height/2)

	## get the walkthrough object and the part to show
	walkthrough = event.data.get("walkthrough")
	to_show = event.data.get('to_show')
	part_to_show = walkthrough.get(to_show)
	
	## get the properties of the part
	style = part_to_show.get("style")
	pos = part_to_show.get("pos")	
	provided_width = part_to_show.get('width')
	provided_height = height = part_to_show.get('height')	
	
	## create the draggable widget based on the style type
	draggable = None
	if style == "wide":
		draggable = DraggableGridWide()
	if style == "wide_noimage":
		draggable = DraggableGridWideNoImage()
	if style == "not_width":
		draggable = DraggableGrid()
	if style == "image":
		draggable = DraggableImage(source=screen.image_manager.getWalkthroughImage(to_show))
		
	## set the label/image of certain for certain style types	
	if hasattr(draggable, "label"):
		draggable.label.text = screen.description_manager.getWalkthroughDescription(to_show)
	if hasattr(draggable, "dialog_image"):
		draggable.dialog_image = screen.image_manager.getWalkthroughImage(to_show)
		
	## set the width and height of the draggable widget, if a height or width are provided, use them instead of the child's dimensions
	## also if the the width or height are strings, interpret them as number of pixels rather than ratio	
	if provided_width:
		if isinstance(provided_width, basestring):
			width = int(provided_width)
		else:
			width = screen.width * provided_width
	if provided_height:
		if isinstance(provided_height, basestring):
			height = int(provided_height)
		else:
			height = screen.height * provided_height
	draggable.size_hint = (None, None)
	draggable.width = width
	draggable.height = height
	
	## set the position of the draggable widget
	if pos:
		pos_x = pos[0]
		pos_y = pos[1]
	else:
		pos_x = pos_x - (width/2)
		pos_y = pos_y - (height/2)	
	draggable.pos_hint_x = None
	draggable.pos_hint_y = None		
	draggable.pos = (pos_x, pos_y)
	
	## add the new draggable widget to the screen and list of child dialogs
	screen.add_widget(draggable)	
	children.append(draggable)

def clearDialogs():
	app = App.get_running_app()
	screen = app.root.get_screen("model_edit")
	global children
	for child in children:
		screen.remove_widget(child)
		
def clearEvents():
	global events
	for event_name, event in events.iteritems():
		if not isinstance(event, basestring):
			removeEvent(event)

	

events = {}
event_type_functions = {}
event_type_functions['trigger'] = processTrigger
event_type_functions['task'] = processTask
event_type_functions['notification'] = processNotification


dialog_mode_functions = {}
dialog_mode_functions["walkthrough"] = processWalkthrough
