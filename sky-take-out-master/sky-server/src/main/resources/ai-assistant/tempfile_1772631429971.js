NEW_FILE_CODE
// ai-chat-widget.js
(function() {
    // 创建 AI 助手浮动按钮
    const chatButton = document.createElement('button');
    chatButton.innerHTML = '🤖 AI 助手';
    chatButton.style.cssText = `
        position: fixed;
        bottom: 20px;
        right: 20px;
        z-index: 9999;
        padding: 15px 25px;
        background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
        color: white;
        border: none;
        border-radius: 50px;
        cursor: pointer;
        box-shadow: 0 4px 15px rgba(0,0,0,0.2);
        font-size: 16px;
        transition: all 0.3s;
    `;
    
    document.body.appendChild(chatButton);
    
    // 创建聊天窗口
    const chatWindow = document.createElement('div');
    chatWindow.style.cssText = `
        position: fixed;
        bottom: 80px;
        right: 20px;
        width: 380px;
        height: 500px;
        background: white;
        border-radius: 15px;
        box-shadow: 0 5px 30px rgba(0,0,0,0.3);
        z-index: 9998;
        display: none;
        flex-direction: column;
        overflow: hidden;
    `;
    
    chatWindow.innerHTML = `
        <div style="background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); 
                    color: white; padding: 15px; font-weight: bold;">
            🤖 AI 智能助手
        </div>
        <div id="chat-messages" style="flex: 1; padding: 15px; overflow-y: auto; background: #f5f5f5;"></div>
        <div style="padding: 15px; border-top: 1px solid #ddd; display: flex;">
            <input type="text" id="chat-input" placeholder="输入问题..." 
                   style="flex: 1; padding: 10px; border: 1px solid #ddd; border-radius: 5px; outline: none;">
            <button id="send-btn" style="margin-left: 10px; padding: 10px 20px; 
                       background: #667eea; color: white; border: none; 
                       border-radius: 5px; cursor: pointer;">发送</button>
        </div>
    `;
    
    document.body.appendChild(chatWindow);
    
    // 切换聊天窗口显示
    chatButton.addEventListener('click', () => {
        chatWindow.style.display = chatWindow.style.display === 'none' ? 'flex' : 'none';
    });
    
    // 发送消息
    const sendBtn = document.getElementById('send-btn');
    const chatInput = document.getElementById('chat-input');
    const chatMessages = document.getElementById('chat-messages');
    
    function addMessage(content, isUser) {
        const msgDiv = document.createElement('div');
        msgDiv.style.cssText = `
            margin-bottom: 15px;
            padding: 10px 15px;
            border-radius: 10px;
            max-width: 80%;
            word-wrap: break-word;
            ${isUser ? 'margin-left: auto; background: #667eea; color: white;' : 
                     'background: white; color: #333;'}
        `;
        msgDiv.textContent = content;
        chatMessages.appendChild(msgDiv);
        chatMessages.scrollTop = chatMessages.scrollHeight;
    }
    
    async function sendMessage() {
        const message = chatInput.value.trim();
        if (!message) return;
        
        addMessage(message, true);
        chatInput.value = '';
        
        // 显示"正在输入..."
        const loadingMsg = document.createElement('div');
        loadingMsg.style.cssText = 'margin-bottom: 15px; color: #999; font-style: italic;';
        loadingMsg.textContent = 'AI 正在思考...';
        chatMessages.appendChild(loadingMsg);
        
        try {
            const response = await fetch('/user/ai/chat', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({ question: message })
            });
            
            const data = await response.json();
            chatMessages.removeChild(loadingMsg);
            
            if (data.code === 1) {
                addMessage(data.data.answer, false);
            } else {
                addMessage('抱歉，出现了一些问题，请稍后再试。', false);
            }
        } catch (error) {
            chatMessages.removeChild(loadingMsg);
            addMessage('网络错误，请稍后再试。', false);
        }
    }
    
    sendBtn.addEventListener('click', sendMessage);
    chatInput.addEventListener('keypress', (e) => {
        if (e.key === 'Enter') sendMessage();
    });
})();
