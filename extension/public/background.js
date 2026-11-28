chrome.action.onClicked.addListener(async () => {
 const url = chrome.runtime.getURL('index.html');
 const tabs = await chrome.tabs.query({url: url + '*'});
 const tab = tabs.find(t => t.id !== undefined);
 if (tab) { await chrome.tabs.update(tab.id, {active:true}); await chrome.windows.update(tab.windowId,{focused:true}); }
 else { await chrome.tabs.create({url}); }
});
